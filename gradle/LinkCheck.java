import java.io.File;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.constantpool.ClassEntry;
import java.lang.classfile.constantpool.MemberRefEntry;
import java.lang.classfile.constantpool.PoolEntry;
import java.lang.classfile.constantpool.FieldRefEntry;
import java.lang.classfile.constantpool.InterfaceMethodRefEntry;
import java.lang.constant.ClassDesc;
import java.lang.invoke.MethodType;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.TreeSet;
import java.util.jar.JarFile;

/**
 * Checks that every Bukkit class, method and field referenced by a jar exists in the given API.
 * Usage: java LinkCheck.java plugin.jar api-classpath label
 * Does not check static vs. instance changes or newly added abstract methods.
 */
public class LinkCheck {

	public static void main(String[] args) throws Exception {
		final List<URL> urls = new ArrayList<>();
		for (final String path : args[1].split(File.pathSeparator)) urls.add(new File(path).toURI().toURL());

		final var missing = new TreeSet<String>();
		int checked = 0;
		try (var api = new URLClassLoader(urls.toArray(URL[]::new), ClassLoader.getPlatformClassLoader());
		     var jar = new JarFile(args[0])) {
			for (final var entry : jar.stream().filter(e -> e.getName().endsWith(".class")).toList()) {
				final ClassModel model = ClassFile.of().parse(jar.getInputStream(entry).readAllBytes());
				final String user = model.thisClass().asInternalName();

				for (final PoolEntry constant : model.constantPool()) {
					if (constant instanceof ClassEntry type) {
						final String name = type.asInternalName().replaceAll("^\\[+L|;$", "");
						if (!isApi(name)) continue;
						checked++;
						if (load(api, name) == null) missing.add(name + " (used by " + user + ")");
					} else if (constant instanceof MemberRefEntry ref && isApi(ref.owner().asInternalName())) {
						checked++;
						final Class<?> owner = load(api, ref.owner().asInternalName());
						final String member = ref.name().stringValue();
						final String descriptor = ref.type().stringValue();
						final boolean found = owner != null && (ref instanceof FieldRefEntry
								? hasField(owner, member, descriptor)
								// a class turned into an interface (or back) also fails to link
								: owner.isInterface() == ref instanceof InterfaceMethodRefEntry
								&& hasMethod(owner, member, descriptor));
						if (!found)
							missing.add(ref.owner().asInternalName() + "." + member + " " + descriptor + " (used by " + user + ")");
					}
				}

				// parameter and return types, e.g. the events of @EventHandler methods
				for (final var method : model.methods()) {
					final var type = method.methodTypeSymbol();
					final var used = new ArrayList<>(type.parameterList());
					used.add(type.returnType());
					for (ClassDesc desc : used) {
						while (desc.isArray()) desc = desc.componentType();
						final String name = desc.descriptorString().replaceAll("^L|;$", "");
						if (isApi(name) && load(api, name) == null) missing.add(name + " (used by " + user + ")");
					}
				}
			}
		}

		if (checked == 0) throw new IllegalStateException("No API references found, is this the right jar?");
		missing.forEach(m -> System.out.println("  missing: " + m));
		System.out.println(args[2] + ": " + checked + " references checked, " + missing.size() + " missing");
		System.exit(missing.isEmpty() ? 0 : 1);
	}

	private static boolean isApi(String name) {
		return name.startsWith("org/bukkit/") || name.startsWith("org/spigotmc/") || name.startsWith("net/md_5/");
	}

	private static Class<?> load(ClassLoader api, String name) {
		try {
			return Class.forName(name.replace('/', '.'), false, api);
		} catch (ClassNotFoundException | NoClassDefFoundError e) {
			return null;
		}
	}

	private static boolean hasField(Class<?> type, String name, String descriptor) {
		if (type == null) return false;
		return Arrays.stream(type.getDeclaredFields())
				.anyMatch(f -> f.getName().equals(name) && f.getType().descriptorString().equals(descriptor))
				|| hasField(type.getSuperclass(), name, descriptor)
				|| Arrays.stream(type.getInterfaces()).anyMatch(i -> hasField(i, name, descriptor));
	}

	private static boolean hasMethod(Class<?> type, String name, String descriptor) {
		if (type == null) return false;
		if (name.equals("<init>"))
			return Arrays.stream(type.getDeclaredConstructors()).anyMatch(c ->
					MethodType.methodType(void.class, c.getParameterTypes()).descriptorString().equals(descriptor));
		return Arrays.stream(type.getDeclaredMethods()).anyMatch(m -> m.getName().equals(name)
				&& MethodType.methodType(m.getReturnType(), m.getParameterTypes()).descriptorString().equals(descriptor))
				|| hasMethod(type.getSuperclass(), name, descriptor)
				|| Arrays.stream(type.getInterfaces()).anyMatch(i -> hasMethod(i, name, descriptor))
				// interfaces also inherit the methods of Object
				|| type.isInterface() && hasMethod(Object.class, name, descriptor);
	}
}

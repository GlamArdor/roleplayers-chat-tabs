package com.glamardor.roleplayerschattabs.compat;

import com.glamardor.roleplayerschattabs.RoleplayersChatTabs;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.fabric.api.event.Event;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.util.Window;
import org.lwjgl.glfw.GLFW;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

/**
 * Gets a left click on a screen before the screen itself does.
 *
 * <p>The chat screen hands a click to the command suggester and the chat log before its own
 * children, and other mods put themselves in front of that as well – Roleplayer's Quill takes every
 * click on its row of symbols at the head of {@code mouseClicked}. Fabric's click event fires in the
 * mouse handler, before {@code mouseClicked} is called at all, so a listener there comes first no
 * matter who else hooks the screen.
 *
 * <p>The event's listener changed shape in 1.21.9: it took the position and the button, and takes a
 * single click object after. A lambda compiled against one shape does not answer the other, so the
 * listener is a proxy that ignores its arguments and asks the mouse where it is.
 */
public final class ClickHook {

	/** Answers whether the click at these GUI coordinates was taken, and if so it goes no further. */
	@FunctionalInterface
	public interface Handler {
		boolean take(double mouseX, double mouseY);
	}

	private ClickHook() {
	}

	public static void register(Screen screen, Handler handler) {
		try {
			Method find = ScreenMouseEvents.class.getMethod("allowMouseClick", Screen.class);
			@SuppressWarnings("unchecked")
			Event<Object> event = (Event<Object>) find.invoke(null, screen);
			Class<?> listenerType = listenerType(find);
			Object listener = Proxy.newProxyInstance(ClickHook.class.getClassLoader(),
					new Class<?>[] {listenerType}, (proxy, method, args) -> switch (method.getName()) {
						case "equals" -> proxy == args[0];
						case "hashCode" -> System.identityHashCode(proxy);
						case "toString" -> "Roleplayer's Chat Tabs click";
						default -> !clicked(handler);
					});
			event.register(listener);
		} catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
			RoleplayersChatTabs.LOGGER.warn("no early click event, the tabs rely on ordinary buttons", error);
		}
	}

	/** The event's listener interface, read from the type the event is declared with. */
	private static Class<?> listenerType(Method find) throws ClassNotFoundException {
		String generic = find.getGenericReturnType().getTypeName();
		int open = generic.indexOf('<');
		String name = generic.substring(open + 1, generic.length() - 1);
		ClassLoader loader = ClickHook.class.getClassLoader();
		try {
			return Class.forName(name, false, loader);
		} catch (ClassNotFoundException printedWithDot) {
			// Some runtimes print a nested interface with a dot where the loader wants a dollar sign.
			int dot = name.lastIndexOf('.');
			return Class.forName(name.substring(0, dot) + '$' + name.substring(dot + 1), false, loader);
		}
	}

	private static boolean clicked(Handler handler) {
		MinecraftClient client = MinecraftClient.getInstance();
		Window window = client.getWindow();
		if (GLFW.glfwGetMouseButton(window.getHandle(), GLFW.GLFW_MOUSE_BUTTON_LEFT) != GLFW.GLFW_PRESS) {
			return false;
		}
		double x = client.mouse.getX() * window.getScaledWidth() / (double) window.getWidth();
		double y = client.mouse.getY() * window.getScaledHeight() / (double) window.getHeight();
		return handler.take(x, y);
	}
}

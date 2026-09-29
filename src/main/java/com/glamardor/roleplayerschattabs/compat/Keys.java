package com.glamardor.roleplayerschattabs.compat;

import com.glamardor.roleplayerschattabs.RoleplayersChatTabs;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

/**
 * Registers a key binding on any version in the range.
 *
 * <p>Up to 1.21.8 a key's category is a plain translation key. From 1.21.9 it is an object of its
 * own, {@code KeyBinding.Category}, made from an identifier, and the old constructor is gone. A jar
 * compiled against one side cannot call the other's constructor directly, so the old one is tried
 * first and the new one is found by its shape when that fails.
 *
 * <p>Both lang files carry the category name under both keys: {@code key.categories.roleplayerschattabs}
 * for the old game, {@code key.category.roleplayerschattabs.main} for the new one.
 */
public final class Keys {

	private static final String OLD_CATEGORY = "key.categories.roleplayerschattabs";
	private static final String NEW_CATEGORY_PATH = "main";

	@Nullable
	private static Object newCategory;

	private Keys() {
	}

	@Nullable
	public static KeyBinding register(String translationKey, int defaultKey) {
		KeyBinding binding;
		try {
			binding = new KeyBinding(translationKey, InputUtil.Type.KEYSYM, defaultKey, OLD_CATEGORY);
		} catch (NoSuchMethodError newerGame) {
			binding = createWithCategoryObject(translationKey, defaultKey);
		}
		if (binding == null) {
			RoleplayersChatTabs.LOGGER.warn("could not create the key binding {}; use the commands instead", translationKey);
			return null;
		}
		return KeyBindingHelper.registerKeyBinding(binding);
	}

	@Nullable
	private static KeyBinding createWithCategoryObject(String translationKey, int defaultKey) {
		try {
			Object category = category();
			if (category == null) {
				return null;
			}
			for (Constructor<?> constructor : KeyBinding.class.getConstructors()) {
				Class<?>[] parameters = constructor.getParameterTypes();
				if (parameters.length == 4
						&& parameters[0] == String.class
						&& parameters[1] == InputUtil.Type.class
						&& parameters[2] == int.class
						&& parameters[3] == category.getClass()) {
					return (KeyBinding) constructor.newInstance(translationKey, InputUtil.Type.KEYSYM,
							defaultKey, category);
				}
			}
		} catch (Throwable error) {
			RoleplayersChatTabs.LOGGER.warn("key binding category lookup failed", error);
		}
		return null;
	}

	/**
	 * The mod's own category, made once: the game refuses to register the same identifier twice.
	 *
	 * <p>Found as the nested record of {@link KeyBinding} with a static factory taking an
	 * identifier, which is exactly {@code Category.create(Identifier)} under whatever name the
	 * runtime mappings give it.
	 */
	@Nullable
	private static Object category() throws ReflectiveOperationException {
		if (newCategory != null) {
			return newCategory;
		}
		Identifier id = Identifier.of(RoleplayersChatTabs.MOD_ID, NEW_CATEGORY_PATH);
		for (Class<?> nested : KeyBinding.class.getDeclaredClasses()) {
			if (!nested.isRecord()) {
				continue;
			}
			for (Method method : nested.getMethods()) {
				if (Modifier.isStatic(method.getModifiers())
						&& method.getReturnType() == nested
						&& method.getParameterCount() == 1
						&& method.getParameterTypes()[0] == Identifier.class) {
					newCategory = method.invoke(null, id);
					return newCategory;
				}
			}
		}
		return null;
	}
}

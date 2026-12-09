package com.glamardor.roleplayerschattabs.chat;

import com.glamardor.roleplayerschattabs.RoleplayersChatTabs;
import com.glamardor.roleplayerschattabs.config.TabsConfig;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.jetbrains.annotations.Nullable;

import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * Decides which tab a line belongs to, from its text alone.
 *
 * <p>Reign sends everything as plain system text, so there is nothing to go on but the wording:
 * the character number in square brackets, the {@code ((} after the colon, the {@code шепчет вам}.
 * The rules are regular expressions in the settings, which is what lets another server with another
 * format use this too.
 *
 * <p>Only the text is looked at, never when or how a line arrived, so the same line always lands in
 * the same place – which is what lets a tab be rebuilt from history at any time.
 */
public final class Classifier {

	private static final Pattern NEVER = Pattern.compile("(?!)");

	private static final Compiled PRIVATE = new Compiled();
	private static final Compiled OOC = new Compiled();
	private static final Compiled IC = new Compiled();

	private Classifier() {
	}

	public static Category classify(Component message) {
		TabsConfig config = TabsConfig.get();
		if (isVanillaPrivate(message)) {
			return config.privateToOoc ? Category.OOC : Category.OTHER;
		}
		String text = message.getString();
		if (PRIVATE.get(config.privatePattern).matcher(text).find()) {
			return config.privateToOoc ? Category.OOC : Category.OTHER;
		}
		if (OOC.get(config.oocPattern).matcher(text).find()) {
			return Category.OOC;
		}
		if (IC.get(config.icPattern).matcher(text).find()) {
			return Category.IC;
		}
		return Category.OTHER;
	}

	/** The game's own /tell, in whatever language the player runs the game in. */
	private static boolean isVanillaPrivate(Component message) {
		if (message.getContents() instanceof TranslatableContents translatable) {
			String key = translatable.getKey();
			return key.equals("commands.message.display.incoming")
					|| key.equals("commands.message.display.outgoing");
		}
		return false;
	}

	/** @return why the rule does not compile, or null when it does. For the settings screens. */
	@Nullable
	public static Component problem(String regex) {
		try {
			Pattern.compile(regex);
			return null;
		} catch (PatternSyntaxException error) {
			return Component.translatable("roleplayerschattabs.config.bad_pattern", error.getDescription());
		}
	}

	/**
	 * One rule, compiled once and again only when its text changes. A rule that does not compile
	 * matches nothing rather than taking the chat down; the settings screen says what is wrong.
	 */
	private static final class Compiled {
		private String source;
		private Pattern pattern = NEVER;

		Pattern get(String regex) {
			if (!regex.equals(source)) {
				source = regex;
				try {
					pattern = regex.isBlank() ? NEVER : Pattern.compile(regex);
				} catch (PatternSyntaxException error) {
					RoleplayersChatTabs.LOGGER.warn("chat rule does not compile, it will match nothing: {}", regex);
					pattern = NEVER;
				}
			}
			return pattern;
		}
	}
}

package com.glamardor.roleplayerschattabs.chat;

/** What a line of chat is, as far as the tabs are concerned. */
public enum Category {
	/** In character: speech, shouts, whispers, actions, dice, descriptions of the scene. */
	IC,
	/** Out of character: the (( )) talk and private messages. */
	OOC,
	/** Everything else: command output, joins and leaves, plugin notices. Only the general tab has it. */
	OTHER
}

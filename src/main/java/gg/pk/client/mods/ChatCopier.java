package gg.pk.client.mods;

/** Lets the chat screen ask the chat HUD for the whole message under the mouse. */
public interface ChatCopier {
    /** The text of the chat message at this screen position, without timestamp, or null when there is none. */
    String pk$messageAt(double mouseX, double mouseY);

    /** Every stored chat message (newest first), as plain text. Used by chat search. */
    java.util.List<String> pk$allMessages();
}

package impl;

public class MarkdownUtilities {
    public static String markdownAssEscaper(String s) {
        return s.replaceAll("([_*\\[\\]()~`>#+\\-=|{}.!\\\\])", "\\\\$1");
    }
}

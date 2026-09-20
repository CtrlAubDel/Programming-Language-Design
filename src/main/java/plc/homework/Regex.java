package plc.homework;

import java.util.regex.Pattern;

/**
 * Contains {@link Pattern} constants, which are compiled regular expressions.
 * See the assignment page for resources on regexes as needed.
 */
public class Regex {

    public static final Pattern
            EMAIL = Pattern.compile("[A-Za-z0-9._-]+@[A-Za-z0-9-]*\\.[a-z]{2,3}"),
            ODD_STRINGS = Pattern.compile("[\\S\\s]{11}([\\S\\s]{2}){0,4}"), // Strings between 10-20 chars (unrestricted), odd lengths only.
            INTEGER_LIST = Pattern.compile("\\[(?:[1-9][0-9]*(?:, ?[1-9][0-9]*)*)?\\]"),  // a list of comma-separated, positive ints in square brackets. Optional single-space allowed after comma. Empty list allowed. Trailing comma not allowed.
            DECIMAL = Pattern.compile("-?(?:0|[1-9][0-9]*)\\.[0-9]+"),       // 2 int values separated by a decimal. Leftmost int must be nonzero. Leading 0s not allowed, trailing 0s allowed. Negatives allowed.
            STRING = Pattern.compile("\"(?:[^\"\\\\]|\\\\[bnrt'\"\\\\])*\"");   // double-quoted string literal. Escape characters (backslash) allowed for newline. Can be empty!
}

package plc.homework;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Contains JUnit tests for {@link Regex}. A framework of the test structure 
 * is provided, you will fill in the remaining pieces.
 *
 * To run tests, either click the run icon on the left margin, which can be used
 * to run all tests or only a specific test. You should make sure your tests are
 * run through IntelliJ (File > Settings > Build, Execution, Deployment > Build
 * Tools > Gradle > Run tests using <em>IntelliJ IDEA</em>). This ensures the
 * name and inputs for the tests are displayed correctly in the run window.
 */
public class RegexTests {

    /**
     * This is a parameterized test for the {@link Regex#EMAIL} regex. The
     * {@link ParameterizedTest} annotation defines this method as a
     * parameterized test, and {@link MethodSource} tells JUnit to look for the
     * static method {@link #testEmailRegex()}.
     *
     * For personal preference, I include a test name as the first parameter
     * which describes what that test should be testing - this is visible in
     * IntelliJ when running the tests (see above note if not working).
     */
    @ParameterizedTest
    @MethodSource
    public void testEmailRegex(String test, String input, boolean success) {
        test(input, Regex.EMAIL, success);
    }

    /**
     * This is the factory method providing test cases for the parameterized
     * test above - note that it is static, takes no arguments, and has the same
     * name as the test. The {@link Arguments} object contains the arguments for
     * each test to be passed to the function above.
     */
    public static Stream<Arguments> testEmailRegex() {
        return Stream.of(
                // Passing Tests
                Arguments.of("Handle alphanumeric", "test123@test.com", true),
                Arguments.of("Handle includes uppercase", "Test123@test.com", true),
                Arguments.of("Handle single-character", "t@test.com", true),
                Arguments.of("Handle includes hyphens", "t-e-s-t@test.com", true),
                Arguments.of("Handle includes underscores", "t_e_s_t@test.com", true),
                Arguments.of("Handle includes periods", "t.e.s.t@test.com", true),
                Arguments.of("Domain is empty", "test@.com", true),
                Arguments.of("Domain alphanumeric", "test@test123.com", true),
                Arguments.of("Domain includes uppercase", "test@Test.com", true),
                Arguments.of("Domain single-character", "test@t.com", true),
                Arguments.of("Domain includes hyphens", "test@t-e-s-t.com", true),

                // Failing Tests
                Arguments.of("Handle missing", "@gmail.com", false),
                Arguments.of("Handle includes symbols", "test!@test.com", false),
                Arguments.of("@ symbol missing", "test.com", false),
                Arguments.of("Domain includes invalid symbols", "test@test_$.!%#.com", false),
                Arguments.of("Domain dot missing", "missingdot@gmailcom", false),
                Arguments.of("TLD missing", "test@test.", false),
                Arguments.of("TLD includes uppercase", "test@test.COM", false),
                Arguments.of("TLD less than 2 characters", "test@test.c", false),
                Arguments.of("TLD more than 3 characters", "test@test.abcd", false),
                Arguments.of("TLD includes numbers", "test@test.12", false),
                Arguments.of("TLD includes symbols", "test@test.c!", false)
        );
    }

    @ParameterizedTest
    @MethodSource
    public void testOddStringsRegex(String test, String input, boolean success) {
        test(input, Regex.ODD_STRINGS, success);
    }

    public static Stream<Arguments> testOddStringsRegex() {
        return Stream.of(
                // Passing Tests
                Arguments.of("11-character string", "celebration", true),
                Arguments.of("11-character uppercase string", "CELEBRATION", true),
                Arguments.of("13-character string", "knowledgeable", true),
                Arguments.of("13-character alphanumeric string", "knowl3dgeable", true),
                Arguments.of("15-character string", "electromagnetic", true),
                Arguments.of("15-character string including symbols", "(knowledgeable)", true),
                Arguments.of("17-character string", "electrocardiogram", true),
                Arguments.of("19-character string", "deindustrialization", true),

                // Failing Tests
                Arguments.of("String less than 10 characters", "apartment", false),
                Arguments.of("String greater than 20 characters", "anticonstitutionalism", false),
                Arguments.of("Even-length string", "architecture", false),
                Arguments.of("10-character string", "apartments", false),
                Arguments.of("20-character string", "internationalization", false)
        );
    }

    @ParameterizedTest
    @MethodSource
    public void testIntegerListRegex(String test, String input, boolean success) {
        test(input, Regex.INTEGER_LIST, success);
    }

    public static Stream<Arguments> testIntegerListRegex() {
        return Stream.of(
                // Passing tests
                Arguments.of("Empty list", "[]", true),
                Arguments.of("One positive integer", "[1]", true),
                Arguments.of("Two integers separated by a comma", "[1,2]", true),
                Arguments.of("Two integers with one optional space", "[1, 2]", true),
                Arguments.of("Multiple integers with optional single spaces", "[1, 2,3, 4]", true),

                // Failing tests
                Arguments.of("Missing left square bracket", "1]", false),
                Arguments.of("Missing right square bracket", "[1", false),
                Arguments.of("Zero-value integer", "[0, 1]", false),
                Arguments.of("Leading zero", "[01]", false),
                Arguments.of("Negative integer", "[-1]", false),
                Arguments.of("Trailing comma", "[1,]", false),
                Arguments.of("Leading comma", "[,1,2]", false),
                Arguments.of("Double commas", "[1,,2,,3]", false),
                Arguments.of("More than one space after comma", "[1,  2]", false)
        );
    }

    @ParameterizedTest
    @MethodSource
    public void testDecimalRegex(String test, String input, boolean success) {
        test(input, Regex.DECIMAL, success);
    }

    public static Stream<Arguments> testDecimalRegex() {
        return Stream.of(
                // Passing tests
                Arguments.of("Single-digit integer and fractional parts", "1.1", true),
                Arguments.of("Negative value", "-1.1", true),
                Arguments.of("Trailing zero", "1.10", true),
                Arguments.of("Multiple digits in both parts", "123456.123456", true),
                Arguments.of("Negative value with multiple digits", "-123456.123456", true),
                Arguments.of("Positive fraction less than 1", "0.1", true),
                Arguments.of("Zero within fractional part", "1.01", true),

                // Failing tests
                Arguments.of("Leading zero in integer part", "01.1", false),
                Arguments.of("Leading zero in negative integer part", "-01.1", false),
                Arguments.of("Negative sign in fractional part", "123456.-123456", false),
                Arguments.of("Positive sign in integer part", "+1.1", false),
                Arguments.of("Positive sign in fractional part", "1.+132", false),
                Arguments.of("Missing integer part", ".5", false),
                Arguments.of("Missing fractional part", "1.", false),
                Arguments.of("Missing decimal point", "1", false)
        );
    }

    @ParameterizedTest
    @MethodSource
    public void testStringRegex(String test, String input, boolean success) {
        test(input, Regex.STRING, success);
    }

    public static Stream<Arguments> testStringRegex() {
        return Stream.of(
                // Passing tests
                Arguments.of("Empty string literal", "\"\"", true),
                Arguments.of("One-character string", "\"a\"", true),
                Arguments.of("Alphanumeric", "\"abc123\"", true),
                Arguments.of("Uppercase and lowercase characters", "\"ABCabc\"", true),
                Arguments.of("Includes symbols", "\"abc!@#$%^&*()-_=+/\"", true),
                Arguments.of("Backspace escape", "\"abc\\b\"", true),
                Arguments.of("Newline escape", "\"abc\\n\"", true),
                Arguments.of("Carriage return escape", "\"abc\\r\"", true),
                Arguments.of("Tab escape", "\"abc\\t\"", true),
                Arguments.of("Single quote escape", "\"abc\\'\"", true),
                Arguments.of("Double quote escape", "\"abc\\\"\"", true),
                Arguments.of("Backslash escape", "\"abc\\\\\"", true),

                // Failing tests
                Arguments.of("Missing closing double quote", "\"abc", false),
                Arguments.of("Missing opening double quote", "abc\"", false),
                Arguments.of("Invalid escape with digits", "\"abc\\123\"", false),
                Arguments.of("Invalid escape character", "\"abc\\q\"", false),
                Arguments.of("Trailing backslash", "\"abc\\", false)
        );
    }

    /**
     * Asserts that the input matches the given pattern. This method doesn't do
     * much now, but you will see this concept in future assignments.
     */
    private static void test(String input, Pattern pattern, boolean success) {
        Assertions.assertEquals(success, pattern.matcher(input).matches());
    }

}

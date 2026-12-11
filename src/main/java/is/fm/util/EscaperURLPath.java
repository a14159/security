package is.fm.util;

import javax.annotation.concurrent.Immutable;

/**
 * Percent-encodes a string as UTF-8, leaving only {@code A-Z a-z 0-9 - . _ ~ ! ' ( ) *} unescaped
 * (the set JavaScript's {@code encodeURIComponent} leaves unescaped). Everything else, including
 * control characters and characters illegal in a URI such as {@code " [ ] { } | \ ^ `}, is escaped.
 *
 * <p>The safe set is RFC 3986 {@code unreserved} plus the sub-delims {@code ! ' ( ) *}, which were
 * never escaped here; escaping them would change signed query strings expected by servers.
 */
@Immutable
public final class EscaperURLPath implements Escaper {

    private static final String SAFE_CHARS =
            "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~!'()*";

    private static final String[] encodeTable = new String[128];

    static {
        for (char ch = 0; ch < 128; ch++) {
            if (SAFE_CHARS.indexOf(ch) < 0) {
                encodeTable[ch] = "%" + toHex(ch / 16) + toHex(ch % 16);
            }
        }
    }

    private static char toHex(int ch) {
        return (char) (ch < 10 ? '0' + ch : 'A' + ch - 10);
    }

    private static void appendUtf8Byte(StringBuilder resultStr, int b) {
        resultStr.append('%').append(toHex((b >> 4) & 0xF)).append(toHex(b & 0xF));
    }

    private static void appendUtf8(StringBuilder resultStr, int codePoint) {
        if (codePoint < 0x800) {
            appendUtf8Byte(resultStr, 0xC0 | (codePoint >> 6));
            appendUtf8Byte(resultStr, 0x80 | (codePoint & 0x3F));
        } else if (codePoint < 0x10000) {
            appendUtf8Byte(resultStr, 0xE0 | (codePoint >> 12));
            appendUtf8Byte(resultStr, 0x80 | ((codePoint >> 6) & 0x3F));
            appendUtf8Byte(resultStr, 0x80 | (codePoint & 0x3F));
        } else {
            appendUtf8Byte(resultStr, 0xF0 | (codePoint >> 18));
            appendUtf8Byte(resultStr, 0x80 | ((codePoint >> 12) & 0x3F));
            appendUtf8Byte(resultStr, 0x80 | ((codePoint >> 6) & 0x3F));
            appendUtf8Byte(resultStr, 0x80 | (codePoint & 0x3F));
        }
    }

    // Kept out of escape() so the exception path does not add to its bytecode size.
    private static IllegalArgumentException unpairedSurrogate(char ch, int index) {
        return new IllegalArgumentException(
                String.format("Unpaired surrogate U+%04X at index %d", (int) ch, index));
    }

    /**
     * @throws IllegalArgumentException if {@code input} contains an unpaired surrogate, which has
     *     no UTF-8 encoding
     */
    @Override
    public String escape(String input) {
//        return URLEncoder.encode(arg, StandardCharsets.UTF_8); // this encored uses "+" for spaces
        final int inputLength = input.length();
        int firstEscapeIndex = 0;
        while (firstEscapeIndex < inputLength) {
            char ch = input.charAt(firstEscapeIndex);
            if (ch >= 128 || encodeTable[ch] != null) {
                break;
            }
            firstEscapeIndex++;
        }
        if (firstEscapeIndex == inputLength) {
            return input;
        }

        final StringBuilder resultStr = new StringBuilder(3 * inputLength / 2);
        resultStr.append(input, 0, firstEscapeIndex);
        for (int i = firstEscapeIndex; i < inputLength; i++) {
            char ch = input.charAt(i);
            if (ch >= 128) {
                if (Character.isSurrogate(ch)) {
                    if (Character.isHighSurrogate(ch) && i + 1 < inputLength) {
                        char low = input.charAt(i + 1);
                        if (Character.isLowSurrogate(low)) {
                            appendUtf8(resultStr, Character.toCodePoint(ch, low));
                            i++;
                            continue;
                        }
                    }
                    throw unpairedSurrogate(ch, i);
                }
                appendUtf8(resultStr, ch);
            } else {
                String encodedCh = encodeTable[ch];
                if (encodedCh != null) {
                    resultStr.append(encodedCh);
                } else {
                    resultStr.append(ch);
                }
            }
        }
        return resultStr.toString();
    }
}

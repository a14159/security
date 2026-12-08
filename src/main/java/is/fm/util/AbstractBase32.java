package is.fm.util;

import javax.annotation.concurrent.Immutable;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Locale;

@Immutable
sealed abstract class AbstractBase32 implements Encoder permits Base32, Base32Hex {

    static final class Alphabet {
        final String name;
        final byte[] upper;
        final byte[] lower;
        final byte[] lookup;

        Alphabet(String name, String chars) {
            this.name = name;
            this.upper = chars.getBytes(StandardCharsets.ISO_8859_1);
            this.lower = chars.toLowerCase(Locale.ROOT).getBytes(StandardCharsets.ISO_8859_1);
            this.lookup = new byte[128];
            Arrays.fill(this.lookup, (byte) -1);
            for (int i = 0; i < upper.length; i++) {
                this.lookup[upper[i]] = (byte) i;
                this.lookup[lower[i]] = (byte) i;
            }
        }
    }

    private final String name;
    private final byte[] alphabet;
    private final byte[] lookup;
    private final boolean padding;
    private final boolean lowerCase;

    AbstractBase32(Alphabet alphabet, boolean lowerCase, boolean padding) {
        this.name = alphabet.name;
        this.alphabet = lowerCase ? alphabet.lower : alphabet.upper;
        this.lookup = alphabet.lookup;
        this.lowerCase = lowerCase;
        this.padding = padding;
    }

    abstract Encoder variant(boolean lowerCase, boolean padding);

    @Override
    public final Encoder lowerCase() {
        return this.lowerCase ? this : variant(true, this.padding);
    }

    @Override
    public final Encoder omitPadding() {
        return !this.padding ? this : variant(this.lowerCase, false);
    }

    @Override
    public final String encode(byte[] bytes) {
        int bytesLength = bytes.length;
        if (bytesLength == 0) {
            return "";
        }
        final byte[] alphabet = this.alphabet;
        int fullGroups = bytesLength / 5;
        int rem = bytesLength % 5;
        int outLen = padding
                ? (fullGroups + (rem == 0 ? 0 : 1)) * 8
                : fullGroups * 8 + (rem * 8 + 4) / 5;
        byte[] out = new byte[outLen];
        int pos = 0;
        int buffer = 0, bitsLeft = 0;
        for (byte b : bytes) {
            buffer = (buffer << 8) | (b & 0xFF);
            bitsLeft += 8;
            while (bitsLeft >= 5) {
                out[pos++] = alphabet[(buffer >> (bitsLeft - 5)) & 0x1F];
                bitsLeft -= 5;
            }
        }
        if (bitsLeft > 0) {
            out[pos++] = alphabet[(buffer << (5 - bitsLeft)) & 0x1F];
        }
        while (pos < outLen) {
            out[pos++] = '=';
        }
        return new String(out, StandardCharsets.ISO_8859_1);
    }

    /**
     * Decodes per RFC 4648. Trailing {@code '='} padding is optional, but if present it must be complete
     * (total length a multiple of 8) and is only accepted by padded variants. Rejects {@code '='} anywhere
     * other than the trailing padding, unpadded lengths that no byte sequence encodes to ({@code % 8} of
     * 1, 3 or 6), and non-zero pad bits in the last character (RFC 4648 section 3.5).
     */
    @Override
    public final byte[] decode(String encoded) {
        final byte[] lookup = this.lookup;
        final int len = encoded.length();
        int dataLen = len;
        while (dataLen > 0 && encoded.charAt(dataLen - 1) == '=') {
            dataLen--;
        }
        if (dataLen != len) {
            if (!padding) {
                throw new IllegalArgumentException(name + " padding is not enabled for this encoding.");
            }
            // Padding must complete the final 8-character group: exactly (8 - dataLen % 8) % 8 '=' chars.
            if (len - dataLen != (-dataLen & 7)) {
                throw invalid("Invalid padding");
            }
        }
        final int rem = dataLen & 7;
        // A final group of 1, 3 or 6 characters cannot be produced by any byte sequence.
        if (((1 << rem) & 0b0100_1010) != 0) {
            throw invalid("Invalid length");
        }
        final int fullGroups = dataLen >>> 3;
        byte[] decoded = new byte[fullGroups * 5 + ((rem * 5) >>> 3)];
        int ci = 0, index = 0;
        // Full 8-character groups decode to 5 bytes each. '=' maps to -1 in the lookup table, so padding
        // before dataLen is rejected as an invalid character. Masking with 0x7F keeps the lookup in bounds;
        // non-ASCII characters are rejected by the OR of the characters exceeding 0x7F instead.
        for (int g = 0; g < fullGroups; g++, ci += 8, index += 5) {
            char c0 = encoded.charAt(ci), c1 = encoded.charAt(ci + 1),
                    c2 = encoded.charAt(ci + 2), c3 = encoded.charAt(ci + 3),
                    c4 = encoded.charAt(ci + 4), c5 = encoded.charAt(ci + 5),
                    c6 = encoded.charAt(ci + 6), c7 = encoded.charAt(ci + 7);
            int v0 = lookup[c0 & 0x7F], v1 = lookup[c1 & 0x7F], v2 = lookup[c2 & 0x7F], v3 = lookup[c3 & 0x7F],
                    v4 = lookup[c4 & 0x7F], v5 = lookup[c5 & 0x7F], v6 = lookup[c6 & 0x7F], v7 = lookup[c7 & 0x7F];
            if ((c0 | c1 | c2 | c3 | c4 | c5 | c6 | c7) > 0x7F || (v0 | v1 | v2 | v3 | v4 | v5 | v6 | v7) < 0) {
                throw invalid("Invalid character");
            }
            long bits = (long) v0 << 35 | (long) v1 << 30 | (long) v2 << 25 | (long) v3 << 20
                    | (long) v4 << 15 | (long) v5 << 10 | (long) v6 << 5 | v7;
            decoded[index] = (byte) (bits >>> 32);
            decoded[index + 1] = (byte) (bits >>> 24);
            decoded[index + 2] = (byte) (bits >>> 16);
            decoded[index + 3] = (byte) (bits >>> 8);
            decoded[index + 4] = (byte) bits;
        }
        // Final partial group (0, 2, 4, 5 or 7 characters).
        int buffer = 0, bitsLeft = 0;
        for (; ci < dataLen; ci++) {
            char c = encoded.charAt(ci);
            int val;
            if (c >= lookup.length || (val = lookup[c]) < 0) {
                throw invalid("Invalid character");
            }
            buffer <<= 5;
            buffer |= val;
            bitsLeft += 5;
            if (bitsLeft >= 8) {
                decoded[index++] = (byte) ((buffer >> (bitsLeft - 8)) & 0xFF);
                bitsLeft -= 8;
            }
        }
        // bitsLeft is at most 4 here; a canonical encoding leaves those bits zero.
        if ((buffer & ((1 << bitsLeft) - 1)) != 0) {
            throw invalid("Non-zero trailing bits");
        }
        return decoded;
    }

    private IllegalArgumentException invalid(String problem) {
        return new IllegalArgumentException(problem + " in " + name + " encoded string.");
    }
}

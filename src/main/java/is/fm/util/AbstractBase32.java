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

    @Override
    public final byte[] decode(String encoded) {
        final byte[] lookup = this.lookup;
        int paddingCount = 0;
        for (int i = encoded.length() - 1; i >= 0 && encoded.charAt(i) == '='; i--) {
            paddingCount++;
        }
        byte[] decoded = new byte[(encoded.length() - paddingCount) * 5 / 8];
        int buffer = 0, bitsLeft = 0, index = 0;
        for (int ci = 0, len = encoded.length(); ci < len; ci++) {
            char c = encoded.charAt(ci);
            if (c == '=') {
                break;
            }
            int val;
            if (c >= lookup.length || (val = lookup[c]) < 0) {
                throw new IllegalArgumentException("Invalid character in " + name + " encoded string.");
            }
            buffer <<= 5;
            buffer |= val;
            bitsLeft += 5;
            if (bitsLeft >= 8) {
                decoded[index++] = (byte) ((buffer >> (bitsLeft - 8)) & 0xFF);
                bitsLeft -= 8;
            }
        }
        return decoded;
    }
}

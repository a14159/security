package is.fm.util;

import javax.annotation.concurrent.Immutable;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Locale;

@Immutable
public final class Base32Hex implements Encoder {

    private static final String BASE32_HEX_ALPHABET = "0123456789ABCDEFGHIJKLMNOPQRSTUV";

    private static final byte[] ALPHABET_UPPER =
            BASE32_HEX_ALPHABET.getBytes(StandardCharsets.ISO_8859_1);
    private static final byte[] ALPHABET_LOWER =
            BASE32_HEX_ALPHABET.toLowerCase(Locale.ROOT).getBytes(StandardCharsets.ISO_8859_1);

    private static final byte[] LOOKUP_UPPER = new byte[128];
    private static final byte[] LOOKUP_LOWER = new byte[128];

    static {
        Arrays.fill(LOOKUP_UPPER, (byte) -1);
        Arrays.fill(LOOKUP_LOWER, (byte) -1);
        for (int i = 0; i < BASE32_HEX_ALPHABET.length(); i++) {
            LOOKUP_UPPER[ALPHABET_UPPER[i]] = (byte) i;
            LOOKUP_LOWER[ALPHABET_LOWER[i]] = (byte) i;
        }
    }

    private static final Base32Hex LOWER_PADDED = new Base32Hex(true, true);
    private static final Base32Hex UPPER_UNPADDED = new Base32Hex(false, false);
    private static final Base32Hex LOWER_UNPADDED = new Base32Hex(true, false);

    private final byte[] alphabet;
    private final byte[] lookup;

    private final boolean padding;
    private final boolean lowerCase;

    public Base32Hex(boolean lowerCase, boolean padding) {
        this.lowerCase = lowerCase;
        if (lowerCase) {
            alphabet = ALPHABET_LOWER;
            lookup = LOOKUP_LOWER;
        } else {
            alphabet = ALPHABET_UPPER;
            lookup = LOOKUP_UPPER;
        }
        this.padding = padding;
    }

    @Override
    public Encoder lowerCase() {
        if (this.lowerCase) {
            return this;
        }
        return this.padding ? LOWER_PADDED : LOWER_UNPADDED;
    }

    @Override
    public Encoder omitPadding() {
        if (!this.padding) {
            return this;
        }
        return this.lowerCase ? LOWER_UNPADDED : UPPER_UNPADDED;
    }

    @Override
    public String encode(byte[] data) {
        int dataLength = data.length;
        if (dataLength == 0) {
            return "";
        }
        final byte[] alphabet = this.alphabet;
        int fullGroups = dataLength / 5;
        int rem = dataLength % 5;
        int outLen = padding
                ? (fullGroups + (rem == 0 ? 0 : 1)) * 8
                : fullGroups * 8 + (rem * 8 + 4) / 5;
        byte[] out = new byte[outLen];
        int pos = 0;
        int buffer = 0, bitsLeft = 0;
        for (int i = 0; i < dataLength; i++) {
            buffer = (buffer << 8) | (data[i] & 0xFF);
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
    public byte[] decode(String base32Hex) {
        final byte[] lookup = this.lookup;
        int paddingCount = 0;
        if (padding) {
            for (int i = base32Hex.length() - 1; i >= 0 && base32Hex.charAt(i) == '='; i--) {
                paddingCount++;
            }
        }
        int buffer = 0, bitsLeft = 0, idx = 0;
        byte[] decoded = new byte[(base32Hex.length() - paddingCount) * 5 / 8];
        for (int i = 0, len = base32Hex.length(); i < len; i++) {
            char c = base32Hex.charAt(i);
            if (c == '=') {
                break;
            }
            int val;
            if (c >= lookup.length || (val = lookup[c]) < 0) {
                throw new IllegalArgumentException("Invalid character in Base32 Hex encoded string.");
            }
            buffer <<= 5;
            buffer |= val;
            bitsLeft += 5;
            if (bitsLeft >= 8) {
                decoded[idx++] = (byte) ((buffer >> (bitsLeft - 8)) & 0xFF);
                bitsLeft -= 8;
            }
        }
        return decoded;
    }
}

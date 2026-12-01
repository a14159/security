package is.fm.util;

import javax.annotation.concurrent.Immutable;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Locale;

@Immutable
public final class Base32 implements Encoder {

    private static final byte[] BASE32_ALPHABET_UPPER =
            "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567".getBytes(StandardCharsets.ISO_8859_1);
    private static final byte[] BASE32_ALPHABET_LOWER =
            "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567".toLowerCase(Locale.ROOT).getBytes(StandardCharsets.ISO_8859_1);

    private static final byte[] LOOKUP = new byte[128];
    static {
        Arrays.fill(LOOKUP, (byte) -1);
        for (int i = 0; i < BASE32_ALPHABET_UPPER.length; i++) {
            LOOKUP[BASE32_ALPHABET_UPPER[i]] = (byte) i;
            LOOKUP[BASE32_ALPHABET_LOWER[i]] = (byte) i;
        }
    }

    private static final Base32 LOWER_PADDED = new Base32(true, true);
    private static final Base32 UPPER_UNPADDED = new Base32(false, false);
    private static final Base32 LOWER_UNPADDED = new Base32(true, false);

    private final byte[] alphabet;

    private final boolean padding;
    private final boolean lowerCase;

    public Base32(boolean lowerCase, boolean padding) {
        this.lowerCase = lowerCase;
        this.alphabet = lowerCase ? BASE32_ALPHABET_LOWER : BASE32_ALPHABET_UPPER;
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
    public byte[] decode(String base32) {
        int paddingCount = 0;
        for (int i = base32.length() - 1; i >= 0 && base32.charAt(i) == '='; i--) {
            paddingCount++;
        }
        byte[] decoded = new byte[(base32.length() - paddingCount) * 5 / 8];
        int buffer = 0, bitsLeft = 0, index = 0;
        for (int ci = 0, len = base32.length(); ci < len; ci++) {
            char c = base32.charAt(ci);
            if (c == '=') break;
            int val;
            if (c >= LOOKUP.length || (val = LOOKUP[c]) < 0) {
                throw new IllegalArgumentException("Invalid character in Base32 encoded string.");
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

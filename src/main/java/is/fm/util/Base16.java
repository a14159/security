package is.fm.util;

import javax.annotation.concurrent.Immutable;
import java.util.HexFormat;

/**
 * Base16 encoding according to Section 8 of RFC 4648.
 */
@Immutable
public final class Base16 implements Encoder {

    private static final HexFormat HEX_UPPER = HexFormat.of().withUpperCase();
    private static final HexFormat HEX_LOWER = HexFormat.of();
    private static final Base16 LOWER = new Base16(true);

    private final HexFormat hexFormat;

    public Base16(boolean lowerCase) {
        this.hexFormat = lowerCase ? HEX_LOWER : HEX_UPPER;
    }

    @Override
    public Encoder lowerCase() {
        return hexFormat == HEX_LOWER ? this : LOWER;
    }

    @Override
    public Encoder omitPadding() {
        return this;
    }

    @Override
    public byte[] decode(String encoded) {
        return hexFormat.parseHex(encoded);
    }

    @Override
    public String encode(byte[] bytes) {
        return hexFormat.formatHex(bytes);
    }
}

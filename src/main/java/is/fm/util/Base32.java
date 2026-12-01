package is.fm.util;

import javax.annotation.concurrent.Immutable;

@Immutable
public final class Base32 extends AbstractBase32 {

    private static final Alphabet ALPHABET =
            new Alphabet("Base32", "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567");

    static final Base32 UPPER_PADDED = new Base32(false, true);
    private static final Base32 LOWER_PADDED = new Base32(true, true);
    private static final Base32 UPPER_UNPADDED = new Base32(false, false);
    private static final Base32 LOWER_UNPADDED = new Base32(true, false);

    public Base32(boolean lowerCase, boolean padding) {
        super(ALPHABET, lowerCase, padding);
    }

    @Override
    Encoder variant(boolean lowerCase, boolean padding) {
        if (lowerCase) {
            return padding ? LOWER_PADDED : LOWER_UNPADDED;
        }
        return padding ? UPPER_PADDED : UPPER_UNPADDED;
    }
}

package is.fm.util;

import javax.annotation.concurrent.Immutable;

@Immutable
public final class Base32Hex extends AbstractBase32 {

    private static final Alphabet ALPHABET =
            new Alphabet("Base32 Hex", "0123456789ABCDEFGHIJKLMNOPQRSTUV");

    static final Base32Hex UPPER_PADDED = new Base32Hex(false, true);
    private static final Base32Hex LOWER_PADDED = new Base32Hex(true, true);
    private static final Base32Hex UPPER_UNPADDED = new Base32Hex(false, false);
    private static final Base32Hex LOWER_UNPADDED = new Base32Hex(true, false);

    public Base32Hex(boolean lowerCase, boolean padding) {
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

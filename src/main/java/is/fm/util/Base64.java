package is.fm.util;

import javax.annotation.concurrent.Immutable;

@Immutable
public final class Base64 implements Encoder {

    private static final Base64 STANDARD_UNPADDED = new Base64(false, false);
    private static final Base64 URL_UNPADDED = new Base64(true, false);

    private final java.util.Base64.Decoder delegateDecoder;
    private final java.util.Base64.Encoder delegateEncoder;

    private final boolean base64URL;
    private final boolean padding;

    public Base64(boolean base64URL, boolean padding) {
        this.base64URL = base64URL;
        this.padding = padding;
        if (base64URL) {
            delegateDecoder = java.util.Base64.getUrlDecoder();
            if (padding)
                delegateEncoder = java.util.Base64.getUrlEncoder();
            else {
                delegateEncoder = java.util.Base64.getUrlEncoder().withoutPadding();
            }
        } else {
            delegateDecoder = java.util.Base64.getDecoder();
            if (padding) {
                delegateEncoder = java.util.Base64.getEncoder();
            } else {
                delegateEncoder = java.util.Base64.getEncoder().withoutPadding();
            }
        }
    }

    @Override
    public Encoder lowerCase() {
        throw new UnsupportedOperationException("Base64 is case-sensitive and does not support lower-case encoding.");
    }

    @Override
    public Encoder omitPadding() {
        if (this.padding) {
            return this.base64URL ? URL_UNPADDED : STANDARD_UNPADDED;
        }
        return this;
    }

    @Override
    public String encode(byte[] bytes) {
        return delegateEncoder.encodeToString(bytes);
    }

    @Override
    public byte[] decode(String encoded) {
        if (!padding && encoded.indexOf('=') >= 0) {
            throw new IllegalArgumentException("Base64 padding is not enabled for this encoding.");
        }
        return delegateDecoder.decode(encoded);
    }
}

package is.fm.util;

import javax.annotation.concurrent.ThreadSafe;

@ThreadSafe
public interface Encoder {

    Encoder lowerCase();

    Encoder omitPadding();

    byte[] decode(String encoded);

    String encode(byte[] bytes);
}

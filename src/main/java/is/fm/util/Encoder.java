package is.fm.util;

public interface Encoder {

    Encoder lowerCase();

    Encoder omitPadding();

    byte[] decode(String encoded);

    String encode(byte[] bytes);
}

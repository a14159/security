package is.fm.util;

public final class Escapers {

    private static final EscaperURLPath urlPathEscaper = new EscaperURLPath();

    private Escapers() {
    }

    public static Escaper nullEscaper() {
        return Escaper.NULL;
    }

    public static Escaper urlPathSegmentEscaper() {
        return urlPathEscaper;
    }
}

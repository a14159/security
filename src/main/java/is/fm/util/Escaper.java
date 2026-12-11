package is.fm.util;

import javax.annotation.concurrent.ThreadSafe;
import java.util.Objects;

@ThreadSafe
@FunctionalInterface
public interface Escaper {
    Escaper NULL = arg -> {
        Objects.requireNonNull(arg);
        return arg;
    };
    String escape(String arg);
}

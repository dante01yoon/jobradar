package com.jobradar.sourcedocument;

import com.jobradar.collection.CollectionFailureException;
import java.io.IOException;
import java.io.InputStream;
import java.util.regex.Pattern;
import org.springframework.core.io.ClassPathResource;

final class FixtureResourcePolicy {

    private static final Pattern SAFE_PATH = Pattern.compile("fixtures/[A-Za-z0-9._/-]{1,240}");

    private FixtureResourcePolicy() {}

    static Resource open(Object configured, String suffix, String adapter) {
        if (!(configured instanceof String path)
                || !SAFE_PATH.matcher(path).matches()
                || path.contains("..")
                || !path.endsWith(suffix)) {
            throw new CollectionFailureException(
                    adapter + "_FIXTURE_PATH_INVALID",
                    adapter + " fixture path is invalid",
                    false);
        }
        ClassPathResource resource = new ClassPathResource(path);
        if (!resource.exists()) {
            throw new CollectionFailureException(
                    adapter + "_FIXTURE_NOT_FOUND",
                    adapter + " fixture does not exist",
                    false);
        }
        try {
            return new Resource(path, resource.getInputStream());
        } catch (IOException exception) {
            throw new CollectionFailureException(
                    adapter + "_FIXTURE_IO",
                    adapter + " fixture could not be opened",
                    true,
                    exception);
        }
    }

    record Resource(String path, InputStream input) implements AutoCloseable {
        @Override
        public void close() throws IOException {
            input.close();
        }
    }
}

import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;

// Java 17 source launcher, no dependency on a network client or build system.
class FetchDictionary {
    public static void main(String[] args) throws Exception {
        var connection = (HttpURLConnection) URI.create(args[0]).toURL().openConnection();
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(90000);
        connection.setInstanceFollowRedirects(false);
        try {
            if (connection.getResponseCode() != 200) {
                throw new java.io.IOException("HTTP " + connection.getResponseCode());
            }
            try (var in = connection.getInputStream()) {
                Files.copy(in, Path.of(args[1]));
            }
        } finally {
            connection.disconnect();
        }
    }
}

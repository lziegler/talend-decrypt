import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.Properties;
import java.util.regex.Pattern;

import org.talend.daikon.crypto.CipherSources;
import org.talend.daikon.crypto.Encryption;

/** The Studio keys file, and decryption of enc:keyName:payload values with its keys. */
class TalendKeys {
    /** Group 1 is the key name, group 2 the payload. */
    static final Pattern ENC_PATTERN =
            Pattern.compile("enc:([A-Za-z0-9._-]+):([A-Za-z0-9+/=_-]+)");

    private final Path path = Path.of(System.getProperty("encryption.keys.file", "studio.keys"));
    private final Properties keys = new Properties();

    TalendKeys() throws IOException {
        try (InputStream in = Files.newInputStream(path)) {
            keys.load(in);
        }
    }

    String decrypt(String keyName, String payload) throws Exception {
        String rawKey = keys.getProperty(keyName);
        if (rawKey == null || rawKey.isBlank()) {
            throw new IllegalStateException("Key not found in " + path + ": " + keyName);
        }
        byte[] key = Base64.getDecoder().decode(rawKey.trim());
        return new Encryption(() -> key, CipherSources.getDefault()).decrypt(payload);
    }
}

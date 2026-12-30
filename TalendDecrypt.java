import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class TalendDecrypt {
    private static final Pattern ENC_PATTERN =
            Pattern.compile("^enc:([A-Za-z0-9._-]+):([A-Za-z0-9+/=_-]+)$");

    public static void main(String[] args) throws Exception {
        String cipherText;
        if (args.length >= 1) {
            cipherText = args[0].trim();
        } else {
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(System.in, StandardCharsets.UTF_8))) {
                cipherText = reader.readLine();
            }
        }

        if (cipherText == null || cipherText.isBlank()) {
            System.err.println("Usage: TalendDecrypt <enc:keyName:payload>");
            System.err.println("   or: printf '%s\\n' '<enc:keyName:payload>' | java ... TalendDecrypt");
            System.exit(1);
        }

        cipherText = cipherText.trim().replace("\\:", ":");
        Matcher matcher = ENC_PATTERN.matcher(cipherText);
        if (!matcher.matches()) {
            throw new IllegalArgumentException("Expected format enc:<keyName>:<payload>");
        }

        String keyName = matcher.group(1);
        String payload = matcher.group(2);

        Path keysPath = Path.of(System.getProperty("encryption.keys.file", "studio.keys"));
        Properties props = new Properties();
        try (InputStream in = Files.newInputStream(keysPath)) {
            props.load(in);
        }

        String rawKey = props.getProperty(keyName);
        if (rawKey == null || rawKey.isBlank()) {
            throw new IllegalStateException("Key not found in " + keysPath + ": " + keyName);
        }
        byte[] keyBytes = Base64.getDecoder().decode(rawKey.trim());

        Class<?> keySourceClass = Class.forName("org.talend.daikon.crypto.KeySource");
        InvocationHandler handler = (proxy, method, methodArgs) -> {
            if ("getKey".equals(method.getName())) {
                return keyBytes;
            }
            throw new UnsupportedOperationException(method.getName());
        };
        Object keySource = Proxy.newProxyInstance(
                keySourceClass.getClassLoader(),
                new Class<?>[]{keySourceClass},
                handler);

        Class<?> cipherSourceClass = Class.forName("org.talend.daikon.crypto.CipherSource");
        Object defaultCipher = Class.forName("org.talend.daikon.crypto.CipherSources")
                .getMethod("getDefault")
                .invoke(null);

        Class<?> encryptionClass = Class.forName("org.talend.daikon.crypto.Encryption");
        Constructor<?> encCtor = encryptionClass.getConstructor(keySourceClass, cipherSourceClass);
        Object encryption = encCtor.newInstance(keySource, defaultCipher);

        String plain = (String) encryptionClass.getMethod("decrypt", String.class)
                .invoke(encryption, payload);
        System.out.println(plain);
    }
}

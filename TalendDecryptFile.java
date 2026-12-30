import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class TalendDecryptFile {
    private static final Pattern ENC_PATTERN =
            Pattern.compile("enc:([A-Za-z0-9._-]+):([A-Za-z0-9+/=_-]+)");

    public static void main(String[] args) throws Exception {
        if (args.length < 1) {
            System.err.println("Usage: TalendDecryptFile <path-to-.item-or-.properties>");
            System.exit(1);
        }

        Path keysPath = Path.of(System.getProperty("encryption.keys.file", "studio.keys"));
        Properties props = new Properties();
        try (InputStream in = Files.newInputStream(keysPath)) {
            props.load(in);
        }

        Class<?> keySourceClass = Class.forName("org.talend.daikon.crypto.KeySource");
        Class<?> cipherSourceClass = Class.forName("org.talend.daikon.crypto.CipherSource");
        Object defaultCipher = Class.forName("org.talend.daikon.crypto.CipherSources")
                .getMethod("getDefault")
                .invoke(null);

        Class<?> encryptionClass = Class.forName("org.talend.daikon.crypto.Encryption");
        Constructor<?> encCtor = encryptionClass.getConstructor(keySourceClass, cipherSourceClass);
        Method decrypt = encryptionClass.getMethod("decrypt", String.class);

        Map<String, Object> encryptionByKey = new HashMap<>();
        String content = Files.readString(Path.of(args[0]), StandardCharsets.UTF_8);

        Matcher matcher = ENC_PATTERN.matcher(content);
        StringBuilder out = new StringBuilder(content.length());
        int ok = 0;
        int failed = 0;

        while (matcher.find()) {
            String fullToken = matcher.group(0);
            String keyName = matcher.group(1);
            String payload = matcher.group(2);
            try {
                Object encryption = encryptionByKey.computeIfAbsent(keyName, k -> {
                    String raw = props.getProperty(k);
                    if (raw == null || raw.isBlank()) {
                        throw new IllegalStateException("Key not found in " + keysPath + ": " + k);
                    }
                    try {
                        byte[] keyBytes = Base64.getDecoder().decode(raw.trim());
                        InvocationHandler handler = (proxy, method, methodArgs) -> {
                            if ("getKey".equals(method.getName())) {
                                return keyBytes;
                            }
                            throw new UnsupportedOperationException(method.getName());
                        };
                        Object ks = Proxy.newProxyInstance(
                                keySourceClass.getClassLoader(),
                                new Class<?>[]{keySourceClass},
                                handler);
                        return encCtor.newInstance(ks, defaultCipher);
                    } catch (Exception ex) {
                        throw new RuntimeException(ex);
                    }
                });
                String plain = (String) decrypt.invoke(encryption, payload);
                matcher.appendReplacement(out, Matcher.quoteReplacement(plain));
                ok++;
            } catch (InvocationTargetException | RuntimeException e) {
                failed++;
                Throwable cause = e.getCause() != null ? e.getCause() : e;
                System.err.println("Failed for key [" + keyName + "]: " + cause);
                matcher.appendReplacement(out, Matcher.quoteReplacement(fullToken));
            }
        }
        matcher.appendTail(out);

        System.err.println("Decrypted: " + ok + ", Failed: " + failed);
        System.out.print(out);
    }
}

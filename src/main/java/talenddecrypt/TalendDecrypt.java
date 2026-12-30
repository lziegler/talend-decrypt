package talenddecrypt;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Base64;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/** Decrypts the enc:keyName:payload values in a text, using the keys in a Studio keys file. */
public class TalendDecrypt {
    /** Group 1 is the key name, group 2 the payload. Each : and = may be escaped with a backslash. */
    static final Pattern ENC_PATTERN =
            Pattern.compile("enc\\\\?:([A-Za-z0-9._-]+)\\\\?:((?:[A-Za-z0-9+/]|\\\\?=)+)");

    /** XML starts with a tag or declaration, possibly after a byte order mark. */
    private static final Pattern XML_START = Pattern.compile("\\uFEFF?\\s*<");

    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;

    private final Properties keys;
    int decrypted;
    int failed;

    TalendDecrypt(Properties keys) {
        this.keys = keys;
    }

    public static void main(String[] args) throws Exception {
        boolean isCsv = args.length > 0 && args[0].equals("--csv");
        String argument = args.length > 0 ? args[0].trim() : "";
        boolean isValue = ENC_PATTERN.matcher(argument).lookingAt();
        String text;
        if (isCsv) {
            text = args.length > 1 ? argument : "";
        } else if (args.length == 0) {
            text = new String(System.in.readAllBytes(), StandardCharsets.UTF_8);
        } else if (isValue || argument.isEmpty()) {
            text = argument;
        } else {
            text = Files.readString(Path.of(argument));
        }
        if (text.isBlank()) {
            System.err.println("Usage: java -jar talend-decrypt.jar <enc:keyName:payload | file>");
            System.err.println("   or: java -jar talend-decrypt.jar --csv <file or folder>...");
            System.err.println("Without an argument, the text to decrypt is read from stdin.");
            System.exit(1);
        }

        Properties keys = new Properties();
        try (InputStream in = Files.newInputStream(
                Path.of(System.getProperty("encryption.keys.file", "studio.keys")))) {
            keys.load(in);
        }

        TalendDecrypt decrypter = new TalendDecrypt(keys);
        String result;
        if (isCsv) {
            CsvReport report = new CsvReport(decrypter);
            for (String path : Arrays.asList(args).subList(1, args.length)) {
                report.add(Path.of(path));
            }
            result = report.toString();
        } else {
            result = decrypter.decryptAll(text);
        }
        if (isValue) {
            System.out.println(result);
        } else {
            // Same encoding as the input, whatever the platform default is
            System.out.write(result.getBytes(StandardCharsets.UTF_8));
        }
        System.out.flush();
        System.err.println("Decrypted: " + decrypter.decrypted + ", Failed: " + decrypter.failed);
        if (decrypter.failed > 0) {
            System.exit(1);
        }
    }

    /**
     * Replaces each encrypted value with its plain text. Values that can't be decrypted are left unchanged.
     * In XML, the plain text is escaped so that the result stays well-formed.
     */
    String decryptAll(String text) {
        boolean isXml = XML_START.matcher(text).lookingAt();
        Matcher matcher = ENC_PATTERN.matcher(text);
        StringBuilder out = new StringBuilder(text.length());
        while (matcher.find()) {
            String keyName = matcher.group(1);
            try {
                String plain = decrypt(keyName, matcher.group(2));
                if (isXml) {
                    plain = escapeXml(plain);
                }
                matcher.appendReplacement(out, Matcher.quoteReplacement(plain));
                decrypted++;
            } catch (Exception e) {
                System.err.println("Failed for key [" + keyName + "]: " + e);
                matcher.appendReplacement(out, "$0");
                failed++;
            }
        }
        return matcher.appendTail(out).toString();
    }

    private static String escapeXml(String text) {
        StringBuilder out = new StringBuilder(text.length());
        text.codePoints().forEach(c -> {
            switch (c) {
                case '&': out.append("&amp;"); break;
                case '<': out.append("&lt;"); break;
                case '>': out.append("&gt;"); break;
                case '"': out.append("&quot;"); break;
                case '\'': out.append("&apos;"); break;
                case '\t': case '\n': case '\r': out.append("&#").append(c).append(';'); break;
                default:
                    if (c < 0x20 || (c >= 0xD800 && c <= 0xDFFF) || c == 0xFFFE || c == 0xFFFF) {
                        throw new IllegalArgumentException("Plain text has a character that XML doesn't allow");
                    }
                    out.appendCodePoint(c);
            }
        });
        return out.toString();
    }

    /** A payload is the Base64 of a 12-byte IV followed by the AES/GCM cipher text. */
    String decrypt(String keyName, String payload) throws Exception {
        String key = keys.getProperty(keyName);
        if (key == null || key.isBlank()) {
            throw new IllegalStateException("Key not found in the keys file");
        }
        byte[] keyBytes = Base64.getDecoder().decode(key.trim());
        byte[] data = Base64.getDecoder().decode(payload.replace("\\", ""));
        if (data.length < IV_BYTES + TAG_BITS / 8) {
            throw new IllegalArgumentException("Payload is too short");
        }
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(keyBytes, "AES"),
                new GCMParameterSpec(TAG_BITS, data, 0, IV_BYTES));
        byte[] plain = cipher.doFinal(data, IV_BYTES, data.length - IV_BYTES);
        return new String(plain, StandardCharsets.UTF_8);
    }
}

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;

public class TalendDecrypt {
    public static void main(String[] args) throws Exception {
        String cipherText;
        if (args.length >= 1) {
            cipherText = args[0];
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
        Matcher matcher = TalendKeys.ENC_PATTERN.matcher(cipherText);
        if (!matcher.matches()) {
            throw new IllegalArgumentException("Expected format enc:<keyName>:<payload>");
        }

        System.out.println(new TalendKeys().decrypt(matcher.group(1), matcher.group(2)));
    }
}

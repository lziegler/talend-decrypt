import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;

public class TalendDecryptFile {
    public static void main(String[] args) throws Exception {
        if (args.length < 1) {
            System.err.println("Usage: TalendDecryptFile <path-to-.item-or-.properties>");
            System.exit(1);
        }

        TalendKeys keys = new TalendKeys();
        String content = Files.readString(Path.of(args[0]), StandardCharsets.UTF_8);

        Matcher matcher = TalendKeys.ENC_PATTERN.matcher(content);
        StringBuilder out = new StringBuilder(content.length());
        int ok = 0;
        int failed = 0;

        while (matcher.find()) {
            String keyName = matcher.group(1);
            try {
                String plain = keys.decrypt(keyName, matcher.group(2));
                matcher.appendReplacement(out, Matcher.quoteReplacement(plain));
                ok++;
            } catch (Exception e) {
                failed++;
                System.err.println("Failed for key [" + keyName + "]: " + e);
                matcher.appendReplacement(out, "$0");
            }
        }
        matcher.appendTail(out);

        System.err.println("Decrypted: " + ok + ", Failed: " + failed);
        System.out.print(out);
    }
}

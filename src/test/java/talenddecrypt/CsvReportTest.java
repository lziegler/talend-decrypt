package talenddecrypt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CsvReportTest {
    @TempDir
    Path folder;

    private String report() throws Exception {
        Properties keys = new Properties();
        keys.setProperty("test.key.v1", TalendDecryptTest.KEY);
        CsvReport report = new CsvReport(new TalendDecrypt(keys));
        report.add(folder);
        return report.toString().replace(folder.toString(), "").replace('\\', '/');
    }

    @Test
    void listsThePropertiesAroundEachEncryptedValue() throws Exception {
        Files.writeString(folder.resolve("job.item"), "<talendfile:ProcessType xmlns:talendfile=\"x\">"
                + "<context name=\"PROD\"><contextParameter name=\"db_host\" value=\"h1\"/>"
                + "<contextParameter name=\"db_password\" value=\"" + TalendDecryptTest.A + "\"/></context>"
                + "<context name=\"NO_PASSWORDS\"><contextParameter name=\"db_host\" value=\"h2\"/></context>"
                + "<node componentName=\"tFTPConnection\"><elementParameter name=\"UNIQUE_NAME\" value=\"tFTPConnection_1\"/>"
                + "<elementParameter field=\"LABEL\" name=\"NOTE\" value=\"skipped\"/>"
                + "<elementParameter name=\"EMPTY\" value=\"&quot;&quot;\"/>"
                + "<elementParameter name=\"PASS\" value=\"" + TalendDecryptTest.AB + "\"/>"
                + "<elementParameter name=\"TABLE\"><elementValue elementRef=\"CELL\" value=\"" + TalendDecryptTest.MARKUP + "\"/>"
                + "</elementParameter></node>"
                + "<node componentName=\"tDBInput\"><elementParameter name=\"USE_EXISTING_CONNECTION\" value=\"true\"/>"
                + "<elementParameter name=\"PASS\" value=\"" + TalendDecryptTest.EMPTY + "\"/></node>"
                + "<node componentName=\"tLogRow\"><elementParameter name=\"UNIQUE_NAME\" value=\"tLogRow_1\"/></node>"
                + "<parameters><elementParameter name=\"PASS\" value=\"enc:missing:AAAA\"/></parameters>"
                + "</talendfile:ProcessType>");
        Files.writeString(Files.createDirectory(folder.resolve("sub")).resolve("connection.item"),
                "<x:Connection xmlns:x=\"y\" Password=\"" + TalendDecryptTest.A + "\" ServerName=\"h\" Port=\"\"/>");
        Files.writeString(folder.resolve("ignored.txt"), TalendDecryptTest.A);

        assertEquals("file,location,name,value,key,error\r\n"
                + "/job.item,\"context PROD\",db_host,h1,,\r\n"
                + "/job.item,\"context PROD\",db_password,a,test.key.v1,\r\n"
                + "/job.item,\"component tFTPConnection_1\",UNIQUE_NAME,tFTPConnection_1,,\r\n"
                + "/job.item,\"component tFTPConnection_1\",PASS,ab,test.key.v1,\r\n"
                + "/job.item,\"component tFTPConnection_1\",CELL,\"<a> & \"\"b\"\" 'c'\t\n\",test.key.v1,\r\n"
                + "/job.item,\"job settings\",PASS,,missing,\"java.lang.IllegalStateException: Key not found in the keys file\"\r\n"
                + "/sub/connection.item,/x:Connection,Password,a,test.key.v1,\r\n"
                + "/sub/connection.item,/x:Connection,ServerName,h,,\r\n", report());
    }

    @Test
    void reportsFilesThatAreNotXml() throws Exception {
        Files.writeString(folder.resolve("broken.item"), "<a>");
        String report = report();
        assertTrue(report.contains("\r\n/broken.item,,,,,\"Not valid XML: "), report);
    }
}

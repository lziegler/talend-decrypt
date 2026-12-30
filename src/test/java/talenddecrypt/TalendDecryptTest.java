package talenddecrypt;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.ByteArrayInputStream;
import java.util.Properties;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;

/** The values were encrypted by Talend's own library (crypto-utils 7.1.28) with a throwaway key. */
class TalendDecryptTest {
    private static final String KEY = "YSB0aHJvd2F3YXkga2V5LCAzMiBieXRlcyBsb25nISE=";
    private static final String SPECIAL = "enc:test.key.v1:FEYi91j5RNUxF0sTwaL6lqFFGA1AO8ZMXEXxTUyn/YGjF8s=";
    private static final String EMPTY = "enc:test.key.v1:jA591mqLG++BcIPkBg+RCiQyDGIntw/mIzfn8Q==";
    private static final String A = "enc:test.key.v1:UF01075IxlGFZUv2YEkVEZR/s0qPWDSg35lQxo0=";
    private static final String AB = "enc:test.key.v1:bF7YGkTqsl98dpFo7eDlHiDrzfJy60N8QzX8YDys";

    private static final String MARKUP = "enc:test.key.v1:u+huwwiL42Kkj6Yo6PCIO/zWs9aRmX6jCAhxRlEc3Y/yyNbTjjSPwXK20A==";
    private static final String CONTROL_CHARACTER = "enc:test.key.v1:DKUJ80+cz7tv1Mh07lQ0+UPrKaUBkWecvGaIPkLjq2dXWwTZ";

    private static String decryptAll(String text) {
        Properties keys = new Properties();
        keys.setProperty("test.key.v1", KEY);
        return new TalendDecrypt(keys).decryptAll(text);
    }

    @Test
    void decryptsEveryValueAndKeepsTheRest() {
        assertEquals("a=p&$1\\ä\nb=\n", decryptAll("a=" + SPECIAL + "\nb=" + EMPTY + "\n"));
    }

    @Test
    void decryptsEscapedValues() {
        String text = "x=" + A + "\ny=" + AB;
        assertEquals("x=a\ny=ab", decryptAll(text.replace(":", "\\:").replace("==", "\\=\\=")));
    }

    @Test
    void keepsXmlWellFormed() throws Exception {
        String xml = decryptAll("\uFEFF<?xml version=\"1.0\"?>\n<a v=\"" + MARKUP + "\">" + MARKUP + "</a>");
        Element a = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(new ByteArrayInputStream(xml.getBytes(UTF_8))).getDocumentElement();
        assertEquals("<a> & \"b\" 'c'\t\n", a.getAttribute("v"));
        assertEquals("<a> & \"b\" 'c'\t\n", a.getTextContent());
    }

    @Test
    void leavesValuesThatXmlCannotHoldUnchanged() {
        String xml = "<a v=\"" + CONTROL_CHARACTER + "\"/>";
        assertEquals(xml, decryptAll(xml));
    }

    @Test
    void leavesValuesItCannotDecryptUnchanged() {
        String text = "enc:missing.key:AAAA enc:test.key.v1:AAAA " + SPECIAL.replace("test.key.v1:", "test.key.v1:AAAA");
        assertEquals(text, decryptAll(text));
    }
}

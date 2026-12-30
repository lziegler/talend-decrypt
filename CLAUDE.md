# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

A small Java command-line app that decrypts the `enc:<keyName>:<payload>` values Talend Studio 8 writes for passwords. The parent folder's `CLAUDE.md` covers the wider WRC engagement. Its "no build step" and `YYYY-MM-DD - <Topic>` naming statements don't apply to the code here.

## Secrets

- `~/.talend/studio.keys` holds the real Studio keys, and decrypted output holds client credentials in plain text. Don't print either into the conversation.
- Test with throwaway keys only, as `TalendDecryptTest` does.

## Commands

```sh
mvn package                                                # build and test, creates target/talend-decrypt.jar
mvn test -Dtest=TalendDecryptTest#<method>                 # one test
```

`README.md` shows how to run the app. With no argument it reads the text to decrypt from stdin. Without `-Dencryption.keys.file` it looks for `studio.keys` in the current directory.

## How it works

- The keys file is a Java properties file of Base64 AES keys, looked up by `<keyName>`.
- A payload is the Base64 of a 12-byte IV followed by AES/GCM cipher text with a 128-bit tag. This is the default format of Talend's `org.talend.daikon.crypto.Encryption` (`crypto-utils`), reimplemented with the JDK so the app has no runtime dependencies. Versions 0.31.12 and 7.1.28 (the one Studio ships) use the same format.
- The values in `TalendDecryptTest` were encrypted by the real 7.1.28 library, so they check compatibility with Talend and shouldn't be regenerated with this code.
- If a Studio upgrade breaks decryption, compare with the `crypto-utils` jar in that Studio, under `plugins` or `configuration/.m2/repository`.

## Behaviour to know about

- Input that starts with `<` is treated as XML, and decrypted values are XML-escaped so the output stays well-formed. A value containing a character XML can't hold counts as failed.
- Values with backslash escaping (`enc\:key\:payload\=`) are accepted, but there is no output escaping for Java properties files, because none here contain `enc:` values.
- A value that can't be decrypted is left unchanged and reported on stderr, and the exit code is 1.
- Output of `""` (two quote characters) is a correct result: it is how Studio stores an empty password. In XML it appears as `&quot;&quot;`.

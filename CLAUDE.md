# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

A small Java command-line app that decrypts the `enc:<keyName>:<payload>` values Talend Studio 8 writes for passwords. The parent folder's `CLAUDE.md` covers the wider WRC engagement. Its "no build step" and `YYYY-MM-DD - <Topic>` naming statements don't apply to the code here.

## Secrets

- `~/.talend/studio.keys` holds the real Studio keys, and decrypted output holds client credentials in plain text. Don't print either into the conversation.
- Unit tests use throwaway keys only. When checking against a real `.item` file, pipe the output through a script that masks the values.

## Commands

```sh
mvn package                                                # build and test, creates target/talend-decrypt.jar
mvn test -Dtest=TalendDecryptTest#<method>                 # one test
```

`README.md` shows how to run the app and what it prints.

## How it works

- The keys file is a Java properties file of Base64 AES keys, looked up by `<keyName>`.
- A payload is the Base64 of a 12-byte IV followed by AES/GCM cipher text with a 128-bit tag. This is the default format of Talend's `org.talend.daikon.crypto.Encryption` (`crypto-utils`), reimplemented with the JDK so the app has no runtime dependencies. Versions 0.31.12 and 7.1.28 (the one Studio ships) use the same format.
- `TalendDecrypt` handles the command line and decryption. `CsvReport` handles `--csv`: it groups properties by component (`node`), context (any element with `contextParameter` children) and job settings (`parameters`), and lists a group only if it has an encrypted value that isn't empty. Most encrypted values in real jobs are empty passwords of components that use a shared connection. Any other element is a group of its own attributes, located by its XML path.
- The values in `TalendDecryptTest` were encrypted by the real 7.1.28 library, so they check compatibility with Talend and shouldn't be regenerated with this code.
- If a Studio upgrade breaks decryption, compare with the `crypto-utils` jar in that Studio, under `plugins` or `configuration/.m2/repository`. The 7.1.28 jar is in `../talend-jars.2026-12-30.tar.xz`.

## Behaviour to know about

- `--csv` rejects files that aren't valid XML with an error row, and doesn't see values in XML comments.
- CSV values are deliberately exact, with only standard CSV quoting. Don't add protection against spreadsheet formulas, such as a leading `'`: it would change passwords. How the file is opened is up to the user.
- Input that starts with `<` is treated as XML, and decrypted values are XML-escaped so the output stays well-formed. A value containing a character XML can't hold counts as failed.
- Values with backslash escaping (`enc\:key\:payload\=`) are accepted, but there is no output escaping for Java properties files, because none here contain `enc:` values.
- Files and stdin are read and written as UTF-8, whatever the platform default is.
- `""` (two quote characters) is how Studio stores an empty password, so it is a correct result. In XML it appears as `&quot;&quot;`.

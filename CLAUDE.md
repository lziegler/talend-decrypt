# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

Two standalone Java command-line tools that decrypt the `enc:<keyName>:<payload>` values Talend Studio 8 writes for passwords. The parent folder's `CLAUDE.md` covers the wider WRC engagement. Its "no build step" and `YYYY-MM-DD - <Topic>` naming statements don't apply to the code here.

## Secrets

- `~/.talend/studio.keys` holds the real Studio keys, and decrypted output holds client credentials in plain text. Don't print either into the conversation.
- To test a change, encrypt a sample value with a throwaway key: pass a random 32-byte Base64 key to `org.talend.daikon.crypto.Encryption` and point `encryption.keys.file` at a properties file containing `<keyName>=<that key>`. Do this in the scratchpad.

## Build and run

There is no build tool and there are no tests. Run from this folder with Java 11 or later (checked with 21):

```sh
javac -cp "libs/*" *.java

# One value, as an argument or as a line on stdin
java "-Dencryption.keys.file=${HOME}/.talend/studio.keys" -cp ".:libs/*" \
  TalendDecrypt "enc:system.encryption.key.v1:<payload>"

# Every value in a file. The decrypted copy goes to stdout
java "-Dencryption.keys.file=${HOME}/.talend/studio.keys" -cp ".:libs/*" \
  TalendDecryptFile <file>.item > <file>.item.txt
```

Without `encryption.keys.file`, both tools look for `studio.keys` in the current directory. On Windows the classpath separator is `;`.

## How it works

- `TalendKeys` holds everything the two tools share: the `enc:` pattern, loading the keys file (a Java properties file of Base64 keys), and decrypting with Talend's own `org.talend.daikon.crypto.Encryption` and `CipherSources.getDefault()`.
- `TalendDecrypt` and `TalendDecryptFile` only handle input, output and errors. `TalendDecrypt` stops with an exception on a bad value, while `TalendDecryptFile` reports it and carries on.

## Behaviour to know about

- `.properties` escaping is only partly handled. `TalendDecrypt` accepts escaped colons (`enc\:key\:payload`) but rejects escaped padding (`\=`). `TalendDecryptFile` silently skips escaped values, which don't count as failures, even though its usage text mentions `.properties` files.
- `TalendDecryptFile` leaves a value it can't decrypt unchanged, reports it on stderr and still exits 0. Check the `Decrypted: n, Failed: n` line.
- `TalendDecryptFile` inserts plain text without XML escaping, so a password containing `&` or `<` makes the output `.item` invalid XML. The output is for reading, not for importing back into Studio.
- Empty output from `TalendDecrypt` can be a correct result: Talend also encrypts empty strings.

## Jars

- `libs/` holds the only jar the tools need, `crypto-utils-0.31.12.jar`. It comes from Talend's public Maven repository (link in `README.md`), which has no other version.
- Studio ships 7.1.28. Values encrypted with either version decrypt with the other, and both default to AES/GCM. If a Studio upgrade breaks decryption, try the `crypto-utils` jar from that Studio, under `plugins` or `configuration/.m2/repository`.
- Keep only one `crypto-utils` version in `libs/`, because `-cp "libs/*"` loads every jar there in no fixed order.
- `talend-jars/` is a local reference copy of jars from Studio, including 7.1.28, with the scripts that collected them. The tools don't use it.

# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

Two standalone Java command-line tools that decrypt the `enc:<keyName>:<payload>` values Talend Studio 8 writes for passwords. The parent folder's `CLAUDE.md` covers the wider WRC engagement. Its "no build step" and `YYYY-MM-DD - <Topic>` naming statements don't apply to the code here.

## Secrets

- `~/.talend/studio.keys` holds the real Studio keys, and decrypted output holds client credentials in plain text. Don't print either into the conversation.
- To test a change, encrypt a sample value with a throwaway key: pass a random 32-byte Base64 key to `org.talend.daikon.crypto.Encryption` and point `encryption.keys.file` at a properties file containing `<keyName>=<that key>`. Do this in the scratchpad.

## Build and run

There is no build tool and there are no tests. Run from this folder with Java 11 or later (checked with 21):

```sh
javac TalendDecrypt.java TalendDecryptFile.java    # needs no classpath

# One value, as an argument or as a line on stdin
java "-Dencryption.keys.file=${HOME}/.talend/studio.keys" -cp ".:libs/*" \
  TalendDecrypt "enc:system.encryption.key.v1:<payload>"

# Every value in a file. The decrypted copy goes to stdout
java "-Dencryption.keys.file=${HOME}/.talend/studio.keys" -cp ".:libs/*" \
  TalendDecryptFile <file>.item > <file>.item.txt
```

Without `encryption.keys.file`, both tools look for `studio.keys` in the current directory. On Windows the classpath separator is `;`.

## How it works

- `<keyName>` is looked up in the keys file, a Java properties file of Base64 keys. The payload is then decrypted with Talend's own `org.talend.daikon.crypto.Encryption` and `CipherSources.getDefault()`.
- The Talend classes are only reached by reflection, with a `Proxy` standing in for `KeySource`. That is why compiling needs no jars, and why a missing or incompatible jar only shows up at run time.
- The two classes share no code, so a fix to the key loading or decryption has to be made in both.

## Behaviour to know about

- `TalendDecrypt` accepts escaped colons (`enc\:key\:payload`), but `TalendDecryptFile` doesn't. It silently skips escaped values, which don't count as failures, even though its usage text mentions `.properties` files.
- `TalendDecryptFile` leaves a value it can't decrypt unchanged, reports it on stderr and still exits 0. Check the `Decrypted: n, Failed: n` line.
- `TalendDecryptFile` inserts plain text without XML escaping, so a password containing `&` or `<` makes the output `.item` invalid XML. The output is for reading, not for importing back into Studio.
- Empty output from `TalendDecrypt` can be a correct result: the example value in `build_run.txt` is an encrypted empty string.

## Jars

- The jars in `libs/` come from a Talend Studio installation (`C:\TalendStudio\studio`). For decryption, `crypto-utils-7.1.28.jar` is enough on its own.
- `libs/copy_jars.ps1` is run from this folder, but `libs/copy_jars.sh` is run from inside `libs/`. The snippet in `libs/more_jars.txt` is also run from inside `libs/`, and collects the jars containing `CryptoHelper` or `PasswordEncryptUtil`.
- `talend-jars.2026-12-30.tar.xz` holds the same files as `libs/`, under a `talend-jars/` folder.

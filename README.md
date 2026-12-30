# Talend Decrypt

Decrypts the `enc:<keyName>:<payload>` passwords that Talend Studio 8 stores, using the Studio's own keys file.

## Dependency

The only jar needed is [crypto-utils-0.31.12.jar](https://talend-update.talend.com/nexus/content/repositories/libraries/org/talend/daikon/crypto-utils/0.31.12/crypto-utils-0.31.12.jar) from Talend's Maven repository. Put it in `libs/`.

## Build

```sh
javac -cp "libs/*" *.java
```

## Decrypt one value

```sh
java "-Dencryption.keys.file=${HOME}/.talend/studio.keys" \
  -cp ".:libs/*" \
  TalendDecrypt "enc:system.encryption.key.v1:GWpM7fFGA.....jwRLyY"
```

## Decrypt a whole file

```sh
java "-Dencryption.keys.file=${HOME}/.talend/studio.keys" \
  -cp ".:libs/*" \
  TalendDecryptFile talendjob_0.1.item
```

# Talend Decrypt

Decrypts the `enc:<keyName>:<payload>` passwords that Talend Studio 8 stores, using the Studio's own keys file.

## Build

Needs Java 11 or later and Maven.

```sh
mvn package
```

## Run

Pass a single value or a file, such as an `.item` file:

```sh
java "-Dencryption.keys.file=${HOME}/.talend/studio.keys" -jar target/talend-decrypt.jar "enc:system.encryption.key.v1:GWpM7fFGA.....jwRLyY"
java "-Dencryption.keys.file=${HOME}/.talend/studio.keys" -jar target/talend-decrypt.jar talendjob_0.1.item
```

Without an argument, it reads the text to decrypt from stdin. Without `-Dencryption.keys.file`, it looks for `studio.keys` in the current directory.

## Output

- The result goes to stdout, so add `> <file>` to save it. It contains plain-text passwords: don't commit or share it.
- In XML files such as `.item`, special characters in passwords are escaped, for example `&` as `&amp;`. A single value is printed as is.
- Values that can't be decrypted are left unchanged and reported on stderr, and the exit code is 1.
- `""` means an empty password.

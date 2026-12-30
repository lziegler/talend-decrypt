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

The result is printed to the terminal and contains plain-text passwords. In XML files such as `.item`, special characters in passwords are escaped, for example `&` as `&amp;`. A single value is printed as is.

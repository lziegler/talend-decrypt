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

### List the passwords as CSV

`--csv` takes files or folders, and searches folders for `.item` files:

```sh
java "-Dencryption.keys.file=${HOME}/.talend/studio.keys" -jar target/talend-decrypt.jar --csv process/ context/ metadata/ > passwords.csv
```

For every component, context, connection or job settings section with an encrypted password, it lists all properties that aren't empty, one per row. Sections where the password is empty are left out, such as components that use a shared connection:

| Column | Content |
|---|---|
| `file` | The `.item` file |
| `location` | The component, context, `job settings`, or the XML path for anything else |
| `name`, `value` | The property, decrypted if it was encrypted |
| `key` | The key it was encrypted with. Filter on this column to see only the passwords |
| `error` | Why the value couldn't be decrypted |

Values are shown as stored in Studio: `"myhost"` is a fixed value, while `context.db_host` refers to a context variable. If a component has `USE_EXISTING_CONNECTION` set to `true`, it uses the connection named in `CONNECTION`, and its own host, user and password are leftovers that aren't used.

The CSV contains the exact values. In Excel, import it with every column declared as text, otherwise values may be run as formulas or lose leading zeros.

## Output

- The result goes to stdout, so add `> <file>` to save it. It contains plain-text passwords: don't commit or share it.
- In XML files such as `.item`, special characters in passwords are escaped, for example `&` as `&amp;`. A single value is printed as is, and so are the passwords in CSV.
- Values that can't be decrypted are left unchanged and reported on stderr. In CSV, the `value` is empty and `error` gives the reason. Either way, the exit code is 1.
- `""` means an empty password. The CSV leaves these out.

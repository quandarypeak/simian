# Simian Similarity Analyzer

Simian detects duplicate code across large codebases in seconds. It is a fast, language-agnostic similarity analyzer that scans source files and reports duplicated blocks of code.

Simian works across a wide range of languages including Java, C#, C, C++, SQL, COBOL, Ruby, Python, Go, JavaScript, TypeScript, JSP, ASP, HTML, XML, Visual Basic, Groovy, and even plain text. It can be used on any human-readable files such as configuration files, deployment descriptors, and more.

More information: https://simian.quandarypeak.com

---

## Quick Start

```bash
java -jar simian.jar "**/*.java"
```

Example with options:

```bash
java -jar simian.jar -threshold=3 "**/*.java"
```

---

## Features

- Language-agnostic duplication detection
- Works on any human-readable file
- Fast analysis for large codebases
- Flexible CLI with powerful filtering options
- Multiple output formats (plain, XML, YAML, etc.)

---

## Installation & Build

### Requirements
- JDK 8+ (tested with JDK 21)

### Build with Gradle

```bash
./gradlew jar
```

Other available tasks:
- `build`
- `dist`
- `deploy`

The generated JAR can be run on any JDK 8 or newer.

---

## Command Line Usage

```bash
java -jar simian.jar [options] [files]
```

### Common Examples

Find all Java files recursively:

```bash
"**/*.java"
```

Find Java files with a lower duplication threshold:

```bash
-threshold=3 "*.java"
```

Scan multiple directories:

```bash
"/dir1/*.java" "/dir2/*.java"
```

Exclude test files:

```bash
-includes=**/*.java -excludes=**/*Test.java
```

Ignore numeric differences:

```bash
-ignoreNumbers "*.java"
```

Output results as XML:

```bash
-formatter=xml "*.rb"
```

Write output to file:

```bash
-formatter=emacs:c:\temp\simian.log "*.rb"
```

Use config file:

```bash
-config=simian.config
```

### Memory Issues

If you encounter:

```
java.lang.OutOfMemoryError
```

Increase heap size:

```bash
java -Xmx1024m -jar simian.jar ...
```

---

## Gradle Integration

Add dependency:

```kotlin
dependencies {
    implementation("simian:simian:4.0.0")
}
```

### Example Task

```kotlin
tasks.register<JavaExec>("simianCheck") {
    val inclFiles = sourceSets["main"].java.srcDirs.map { "-includes=${it.path}/**/*.java" }

    mainClass.set("-jar")
    args(
        layout.projectDirectory.file("libs/simian-4.0.0.jar").asFile.absolutePath,
        *inclFiles.toTypedArray()
    )
}
```

### Common Customizations

Exclude test files:

```kotlin
val exclFiles = sourceSets["main"].java.srcDirs.map { "-excludes=${it.path}/**/*Test.java" }
```

Change duplication threshold:

```kotlin
"-threshold=6"
```

Force language:

```kotlin
"-language=java"
```

Fail build on duplication:

```kotlin
"-failureProperty=test.failure"
```

Output to file:

```kotlin
"-formatter=plain:simian-log.txt"
```

---

## Simian Configuration Options
| Option                | Languages                                              | Default | Possible values                                                                                                           | Description                                                                                                                                       |
|-----------------------|--------------------------------------------------------|---------|---------------------------------------------------------------------------------------------------------------------------|---------------------------------------------------------------------------------------------------------------------------------------------------|
| formatter             | all                                                    | none    | plain, xml, emacs, vs (visual studio), yaml, null                                                                         | Specifies the format in which processing results will be produced.                                                                                 |
| threshold             | all                                                    | 6       | integer >= 2                                                                                                              | Matches will contain at least the specified number of lines.                                                                                       |
| language              | n/a                                                    | none    | java, c#, cs, csharp, c, c++, cpp, cplusplus, js, javascript, ts, typescript, go, cobol, abap, rb, ruby, py, python, vb, jsp, html, xml, groovy, asm390   | Assumes all files are in the specified language.                                                                                                   |
| defaultLanguage       | n/a                                                    | none    | java, c#, cs, csharp, c, c++, cpp, cplusplus, js, javascript, ts, typescript, go, cobol, abap, rb, ruby, py, python, vb, jsp, html, xml, groovy, asm390   | Assumes files are in the specified language if none can be inferred.                                                                              |
| failOnDuplication     | all                                                    | true    | boolean                                                                                                                   | Causes the checker to fail the current process if duplication is detected.                                                                         |
| reportDuplicateText   | all                                                    | false   | boolean                                                                                                                   | Prints the duplicate text in reports.                                                                                                              |
| ignoreBlocks          | all                                                    | none    | string                                                                                                                    | Ignores all lines between specified START/END markers, e.g. `-ignoreBlocks=simian-off:simian-on`. Markers are matched case-insensitively against comment text as a prefix, after the comment delimiter and any following whitespace — so `// simian-off`, `//simian-off`, `# simian-off`, and `/* simian-off */` are all recognized the same way. A marker must be followed by a word boundary to count (`simian-off:`, `simian-off `, or end-of-comment all match; `simian-offline` or `simian-off-by-design` do not). Because matching is prefix-based rather than semantic, a comment that merely explains the marker but happens to start with its exact text followed by a word boundary (e.g. `// simian-off: see docs for why this exists`) is indistinguishable from a real directive and will still toggle the block — avoid starting an unrelated comment with the literal marker text. Also supported in `--` comments (SQL only, the one language that enables this delimiter). Two confirmed gaps, planned to be considered in the future: markers are **not** recognized inside real VB comments (VB's actual comment character is `'`, which the tokenizer treats as a string-quote delimiter, not a comment delimiter — `-ignoreBlocks` has no visibility into it regardless of whitespace); and inside Ruby's `=begin`/`=end` doc-comment blocks (those are tokenized as ordinary words, not comments — the block itself is still suppressed via a separate, hardcoded mechanism, but a user's own `-ignoreBlocks` marker placed in its body text, outside of a real `#` line comment, won't be recognized). Plain-text files (XML/HTML/JSP/ASP/Text/Swift) have no comment concept at all, so a marker there must appear as literal content on its own line rather than inside a comment. |
| ignoreCurlyBraces     | Java, C#, C, C++, JavaScript, TypeScript, Go, Python, Ruby, Groovy | false   | boolean                                                                                                                   | Curly braces are ignored.                                                                                                                          |
| ignoreIdentifiers     | Java, C#, C, C++, JavaScript, TypeScript, Go, COBOL, Python, Ruby, Groovy | false   | boolean                                                                                                                   | Completely ignores all identifiers.                                                                                                                |
| ignoreIdentifierCase  | Java, C#, C, C++, JavaScript, TypeScript, Go, COBOL, Python, Ruby, Groovy | true    | boolean                                                                                                                   | Matches identifiers irrespective of case, e.g. `MyVariableName` and `myvariablename` would both match.                                             |
| ignoreRegions         | C#                                                     | false   | boolean                                                                                                                   | Ignore lines between `#region`/`#endregion`.                                                                                                       |
| ignoreStrings         | Java, C#, C, C++, JavaScript, TypeScript, Go, COBOL, Python, Ruby, SQL, Groovy | false   | boolean                                                                                                                   | Ignores the contents of string literals; template literals are also suppressed in TypeScript; raw string literals (backtick strings) are suppressed in Go. |
| ignoreStringCase      | Java, C#, C, C++, JavaScript, TypeScript, Go, COBOL, Python, Ruby, SQL, Groovy | true    | boolean                                                                                                                   | `"Hello, World"` and `"HELLO, WORLD"` would both match.                                                                                            |
| ignoreNumbers         | Java, C#, C, C++, JavaScript, TypeScript, Go, COBOL, Python, Ruby, SQL, Groovy | false   | boolean                                                                                                                   | `int x = 1;` and `int x = 576;` would both match.                                                                                                  |
| ignoreCharacters      | Java, C#, C, C++, JavaScript, TypeScript, Go, COBOL, Ruby, Groovy | false   | boolean                                                                                                                   | `'A'` and `'Z'` would both match.                                                                                                                  |
| ignoreCharacterCase   | Java, C#, C, C++, JavaScript, TypeScript, Go, COBOL, Ruby, Groovy | true    | boolean                                                                                                                   | `'A'` and `'a'` would both match.                                                                                                                  |
| ignoreLiterals        | Java, C#, C, C++, JavaScript, TypeScript, Go, COBOL, Python, Ruby, SQL, Groovy | false   | boolean                                                                                                                   | `'A'`, `"one"` and `27.8` would all match.                                                                                                         |
| ignoreSubtypeNames    | Java, C, TypeScript, Go, Python, Groovy               | false   | boolean                                                                                                                   | `BufferedReader`, `StringReader` and `Reader` would all match.                                                                                     |
| ignoreModifiers       | Java, C#, C, C++, JavaScript, TypeScript, Go, Python, Groovy | true    | boolean                                                                                                                   | Ignores modifiers such as `public`, `protected`, `static`, `async`, `readonly`, `declare`, etc. In Go: `const`, `var`, `func`, `type`, `defer`. In TypeScript/JavaScript, `get`/`set` and the other contextual keywords (`readonly`, `declare`, `namespace`, `module`, `abstract`, `override`, `out`, `satisfies`, `from`, `of`, `is`, `as`) are only stripped in their genuine keyword position (e.g. `get fahrenheit() {}`) — never when used as an ordinary method, property, or parameter name (e.g. `cache.get(key)`, `{ get: load }`).           |
| ignoreVariableNames   | Java, C, TypeScript, Go, Python, Groovy               | false   | boolean                                                                                                                   | Completely ignores variable names (field, parameter and local), e.g. `int foo = 1;` and `int bar = 1` would both match.                            |
| ignoreTypeAnnotations | TypeScript                                            | false   | boolean                                                                                                                   | Ignores TypeScript type annotations; `let x: string` and `let x: number` would both match. Simple, union, generic, array, and tuple types (e.g. `[string[], number]`) are fully suppressed. |
| balanceParentheses    | Java, C#, C, C++, JavaScript, TypeScript, Go, COBOL, Python, Ruby, SQL, Groovy | false   | boolean                                                                                                                   | Ensures that expressions inside parentheses split across multiple physical lines are considered as one.                                            |
| balanceCurlyBraces    | Ruby                                                  | false   | boolean                                                                                                                   | Ensures that expressions inside curly braces split across multiple physical lines are considered as one.                                           |
| balanceSquareBrackets | Java, C#, C, C++, JavaScript, TypeScript, Go, Python, Ruby, Groovy | false   | boolean                                                                                                                   | Ensures that expressions inside square brackets split across multiple physical lines are considered as one; defaults to false.                      |

---

## Supported Languages

Simian recognizes file extensions for:

- Java, JSP
- C, C++, C#
- Go
- Ruby
- COBOL
- ABAP
- ASP
- Python
- PHP
- JavaScript, TypeScript
- XML, HTML, CSS
- Sass, Less
- Markdown
- Visual Basic
- Groovy
- Plain text (fallback)

---

## License
Simian Similarity Analyzer is licensed under the [Apache Software License, Version 2.0](https://www.apache.org/licenses/LICENSE-2.0.txt).

---

## Contributing

Contributions are welcome.

- Submit a pull request
- Follow [Git Flow](https://www.atlassian.com/git/tutorials/comparing-workflows/gitflow-workflow)
- Follow [Google Java Style Guide](https://google.github.io/styleguide/javaguide.html)

Contact: simian@quandarypeak.com

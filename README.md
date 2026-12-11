<p align="center">
  <a href="https://simplelocalize.io/">
    <img src="static/logo-square-white-rounded.png" width="96" height="96">
  </a>
</p>
<h3 align="center">Translation Management for software projects</h3>
<p align="center">The easiest way to manage translation files for web and mobile apps.</p>

[![codecov](https://codecov.io/gh/simplelocalize/simplelocalize-cli/branch/master/graph/badge.svg)](https://codecov.io/gh/simplelocalize/simplelocalize-cli)

SimpleLocalize CLI is a command-line tool that allows you to manage translations in your software project,
and it's a great tool for CI/CD pipelines and localization automation.

- [Synchronize files](https://simplelocalize.io/command-line-tool/) - keep in sync all your translation files
- [Auto-translate](https://simplelocalize.io/auto-translation/) - auto-translate texts in seconds
- [Check translations](https://simplelocalize.io/docs/cli/check-translations/) - stop a release when translations are not ready
- [Host translations](https://simplelocalize.io/translation-hosting/) - manage your hosted translations
- [GitHub Actions support](https://github.com/simplelocalize/github-action-cli/) - seamless integration with GitHub Actions

## Installation

The installation process is automated by command-line scripts. Both scripts for Windows (PowerShell) and macOS/Linux/Windows downloads a binary file with CLI, copies it to user files and makes it available to run anywhere in the system from a command-line. The CLI supports macOS (both Apple Silicon and Intel), Linux (x86 and ARM64), and Windows.

```bash
# macOS / Linux / Windows (WSL) 
curl -s https://get.simplelocalize.io/2.13/install | bash

# Windows (PowerShell)
. { iwr -useb https://get.simplelocalize.io/2.13/install-windows } | iex;

# npm - https://github.com/simplelocalize/simplelocalize-cli-npm
npm install @simplelocalize/cli
```

[Documentation: Installation](https://simplelocalize.io/docs/cli/get-started/#installation)

## Usage

The command-line tool offers several commands to execute. All of them requires Project API Key that is unique for each project. 
You can set `apiKey` via [configuration file](https://simplelocalize.io/docs/cli/configuration/), pass it as parameter with `--apiKey` or by environment variable `SIMPLELOCALIZE_API_KEY`.

```bash
simplelocalize [command] ...parameters
```

[Documentation: Get started](https://simplelocalize.io/docs/cli/get-started/)

## Upload translations

Upload command takes your local files and uploads them to SimpleLocalize.

```bash
simplelocalize upload 
  --apiKey PROJECT_API_KEY
  --uploadPath INPUT_FILE
  --uploadFormat FILE_FORMAT
  --uploadLanguageKey en
```

[Documentation: Upload translations](https://simplelocalize.io/docs/cli/upload-translations/)

## Download translations

Download command takes translations from SimpleLocalize and saves them to your local files.

```bash
simplelocalize download 
  --apiKey PROJECT_API_KEY
  --downloadPath DOWNLOAD_PATH
  --downloadFormat FILE_FORMAT
  --downloadLanguageKey en,de,fr
```

[Documentation: Download translations](https://simplelocalize.io/docs/cli/download-translations/)

## Auto-translate strings

Auto-translate command starts auto-translation tasks for project languages and waits for the finish. 

```bash
simplelocalize auto-translate --apiKey PROJECT_API_KEY
```

[Documentation: Auto-translate](https://simplelocalize.io/docs/cli/auto-translate/)

## Check translations

Check command fails your CI/CD pipeline when translations are not ready to release: some are missing, not reviewed or have QA issues.

```bash
simplelocalize check
  --apiKey PROJECT_API_KEY
  --coverage 100
  --acceptance 90
  --quality HIGH
```

[Documentation: Check translations](https://simplelocalize.io/docs/cli/check-translations/)

## Translation Hosting

There are two commands that operates on [translation hosting](https://simplelocalize.io/translation-hosting/) resources which is `publish` and `pull`.

### Publish translations

Publish translations between translation editor and hosting or between hosting environments.

```bash
simplelocalize publish
  --apiKey PROJECT_API_KEY
  --environment _latest
```

[Documentation: Publish translations](https://simplelocalize.io/docs/cli/other-commands/#publish-translations)

### Pull resources

Pull command downloads files from translation hosting.

```bash
simplelocalize pull
  --apiKey PROJECT_API_KEY
  --pullPath ./hosting/
  --environment _latest
```

[Documentation: Pull translations](https://simplelocalize.io/docs/cli/other-commands/#pull-translations)

## Additional commands

### Initialize configuration file

Command creates a sample [configuration file](https://simplelocalize.io/docs/cli/configuration/) in the current directory.

```bash
simplelocalize init
```

[Documentation: Initialize configuration file](https://simplelocalize.io/docs/cli/other-commands/#initialize-configuration-file)

### Get project details

Command gets project details and prints them.

```bash
simplelocalize status --apiKey PROJECT_API_KEY
```

[Documentation: Get project details](https://simplelocalize.io/docs/cli/other-commands/#get-project-details)

### Delete deprecated keys

Command deletes translation keys deprecated more than given number of days ago. Without `--force` it only lists the keys.

```bash
simplelocalize cleanup --apiKey PROJECT_API_KEY --deprecatedOlderThan 30 --force
```

[Documentation: Delete deprecated keys](https://simplelocalize.io/docs/cli/other-commands/#delete-deprecated-keys)

### Purge translations

Command removes all translations, translation keys and languages.

```bash
simplelocalize purge --apiKey PROJECT_API_KEY
```

[Documentation: Purge translations](https://simplelocalize.io/docs/cli/other-commands/#purge-translations)

### Extract translation keys

Extract command finds translation keys and translations from the source code.

```bash
simplelocalize extract --searchDir SEARCH_DIRECTORY --projectType PROJECT_TYPE 
```

[Documentation: Extract translation keys](https://simplelocalize.io/docs/cli/i18n-keys-extraction/)

## Configuration file

Create configuration file to simplify the bash commands. Arguments used in command always override properties set in the configuration file.

```bash
# It load simplelocalize.yml file by default
simplelocalize upload
```

[Documentation: Configuration file](https://simplelocalize.io/docs/cli/configuration/)

### Language mapping (2.11+)

Mapping between SimpleLocalize language key and {lang} placeholder.
On download the SimpleLocalize language key is mapped to the {lang} placeholder,
On upload the {lang} placeholder is mapped back to the SimpleLocalize language key.
This can be used to customize where files are downloaded,
e.g., to download 'en' to '/values/' instead of '/values-en/'.

```yaml
downloadPath: ./res/values{lang}/strings.xml
downloadFormat: android-strings
mappings:
  lang:
    - languageKey: "en"
      placeholder: ""      # download 'en' to ./res/values/strings.xml
    - languageKey: "de"
      placeholder: "-de"   # download 'de' to ./res/values-de/strings.xml
```

## Proxy support

SimpleLocalize CLI supports HTTP and HTTPS proxies, and it respects the `http_proxy`, `https_proxy` environment
variables.

Here are some examples of how to set proxy environment variables in Linux and macOS:

```bash
export http_proxy=http://someproxy.com
export http_proxy=http://someproxy.com:8080
export http_proxy=http://user:password@someproxy.com:8080
```


## Support

Please refer to the [official SimpleLocalize documentation](https://simplelocalize.io/docs/cli/get-started/). That should help you troubleshoot common issues. For additional help, you can reach out to us on one of these channels:

- [GitHub](https://github.com/simplelocalize/simplelocalize-cli/issues) (Bug and issue reports)
- [Email](mailto:contact@simplelocalize.io) (General support)
- [Changelog](https://simplelocalize.io/changelog/) (Product updates)
- [YouTube](https://www.youtube.com/channel/UCBpYo2UnHwDGyK175SAKTig) (How-to tutorials)

## License

See [LICENSE](/LICENSE) for more details.

# Releasing Nothing Player

Версии приложения ведутся через Git-теги и GitHub Releases.

1. В `app/build.gradle.kts` обновите значение по умолчанию `versionName` и увеличьте `versionCode` для локальных сборок.
2. Создайте коммит и отправьте его в `main`.
3. Создайте и отправьте тег в формате `vMAJOR.MINOR.PATCH`, например:

```powershell
git tag -a v0.3.0 -m "Nothing Player 0.3.0"
git push origin v0.3.0
```

После отправки тега workflow `Release Android APK` скачает проверенные vendor-зависимости, соберёт APK и создаст GitHub Release с прикреплённым файлом. Версия APK для tag-сборки берётся из имени тега, а номер сборки — из номера запуска GitHub Actions.

Ручной запуск доступен во вкладке **Actions → Release Android APK → Run workflow**. Для ручного запуска APK загружается как Actions artifact; GitHub Release создаётся только для тегов `v*.*.*`.

## Подпись релиза и восстановление после ошибки Base64

Используйте **тот же приватный ключ**, которым подписан установленный релиз. Не генерируйте новый ключ для исправления ошибки CI: обычное обновление Android требует совместимой подписи. Не помещайте keystore, пароли или Base64 в Git, PR, логи или чат.

В Settings → Secrets and variables → Actions задайте четыре repository secrets:

- `ANDROID_KEYSTORE_BASE64` — стандартный Base64 бинарного JKS/PKCS12 файла, без кавычек, префикса data URI или имени файла.
- `ANDROID_KEYSTORE_PASSWORD` — пароль хранилища.
- `ANDROID_KEY_PASSWORD` — пароль приватного ключа.
- `ANDROID_KEY_ALIAS` — alias приватного ключа.

Если возникает `base64: error: invalid input`, повторно закодируйте оригинальный keystore локально. Пример с GitHub CLI (путь к файлу замените на фактический):

```powershell
$keystore = (Resolve-Path ".\release.jks").Path
[Convert]::ToBase64String([IO.File]::ReadAllBytes($keystore)) | gh secret set ANDROID_KEYSTORE_BASE64 --repo Noloquideus/nothing-player
```

Linux:

```bash
base64 -w 0 /path/to/original-release.jks | gh secret set ANDROID_KEYSTORE_BASE64 --repo Noloquideus/nothing-player
```

Новый preflight допускает переносы строк, CRLF и пробелы в Base64, но отклоняет невалидные данные, пустое хранилище, неверные пароль и alias. Ключ проверяется до загрузки Android SDK, хранится во временной директории runner с ограниченными правами, а затем удаляется. Временный или debug-ключ не используется для публикации релиза.

Для проверки без production secrets запустите в Linux с JDK 17:

```bash
bash scripts/test-release-signing.sh
```

После исправления секрета можно повторить неудачный запуск старого тега (он использует исходный commit/workflow). Для использования обновлённого workflow сначала влейте исправление в main и запустите ручную сборку с main; для публикации создайте новый тег на исправленном коммите. Не перемещайте уже опубликованные теги.

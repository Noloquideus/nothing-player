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

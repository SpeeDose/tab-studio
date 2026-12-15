# Публикация TAB Studio на GitHub

Репозиторий: https://github.com/SpeeDose/tab-studio.

## Обновление исходников

Выполняйте команды из папки TAB-Studio:

```powershell
git status
git add src build.gradle gradle.properties README.md CHANGELOG.md docs tools .github .gitignore .gitattributes
git diff --cached --stat
git commit -m "Describe the change"
git push origin main
```

Сборки, игровые конфиги, логи и личные файлы в Git не добавляются.
В `gradle.properties` измените `mod_version` на номер следующей версии.
Для локальной сборки нужна Java 21; путь к Java задаётся через `JAVA_HOME`,
машинные абсолютные пути в репозитории не хранятся.

## Выпуск версии

1. Отправьте готовые исходники в main и дождитесь зелёного Build and verify.
2. На странице GitHub Releases создайте релиз с тегом, например `v1.0.3`,
   указывающим на коммит с этими исходниками. Укажите изменения.
3. Опубликуйте релиз. Workflow Build published release проверит проект,
   соберёт версию из тега и прикрепит
   `tab-studio-fabric-mc1.21.11-1.0.3.jar`.
4. Если прикрепляете JAR вручную, используйте указанное имя и правильную
   версию внутри fabric.mod.json. Workflow не перезаписывает существующий
   файл с тем же именем. Для ручной публикации достаточно приложить JAR
   и выключить автоматический release workflow, если он не нужен.
5. Для уведомлений обычных игроков репозиторий должен быть публичным,
   релиз — опубликованным стабильным, JAR — доступным в Assets.

Обычный push, Git-тег без Release, черновик и prerelease не уведомляют
игроков. Проверка запускается после входа и раз в 5 минут при активном
подключении. О каждой версии сообщение показывается один раз за
подключение. Если GitHub ограничивает запросы или недоступен, пауза
увеличивается; при приватном репозитории повторная проверка не чаще
одного раза в 30 минут. После выпуска новой версии не нужно менять
ссылку внутри ранее установленного мода.

Первая версия с проверкой — 1.0.2. Она сможет уведомить о 1.0.3 и выше.
Старым 1.0.0/1.0.1 нужно сначала обновиться до версии с проверкой.

## Тестирование

- `./gradlew.bat build` — сборка и проверки семантических версий,
  отсеивания неподходящих релизов, уведомлений при входе/во время игры,
  отсутствия повторов, ETag/304, 404, rate limit и ошибок сети.
- `./gradlew.bat -PstudioSmoke runStudioSmoke` — реальный игровой клиент
  и локальный сервер, включая цветное сообщение с рабочей ссылкой.
- `./gradlew.bat -PstudioSmoke -PstudioWithMmh -PmmhJar=... runStudioSmoke`
  — совместная установка с готовым MMH.
- Для нативных проверок MacroKeyBinds можно задать
  `-PmacroKeyBindsJar=...`. На Windows по умолчанию используется файл из
  `%APPDATA%/.minecraft/mods/1.21.11-macrokeybinds-fabric-1.3.1.jar`.

GitHub API: https://docs.github.com/en/rest/releases/releases.
Паузы и условные запросы: https://docs.github.com/en/rest/using-the-rest-api/best-practices-for-using-the-rest-api.

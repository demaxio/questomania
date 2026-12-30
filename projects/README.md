# Сборка APK из сохранённых проектов (`.qmania.zip`)

В эту папку сохраняются собранные debug-APK для пользовательских проектов, созданных через команду:

```bash
./build_project_apk.sh путь_к_проекту.qmania.zip
```

Или по ссылке с Google Диска:

```bash
./build_project_apk.sh "https://drive.google.com/file/d/FILE_ID/view?usp=sharing"
```

Скрипт распаковывает `story.json` и медиафайлы в `app/src/main/assets/imported_project/`, выполняет `gradle :app:assembleDebug --stacktrace --no-daemon`, проверяет наличие `app/build/outputs/apk/debug/app-debug.apk` и сохраняет готовый APK сюда под именем `<project>-debug.apk`.

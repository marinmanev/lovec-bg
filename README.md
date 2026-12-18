# Ловец БГ – подготовка за придобиване право на лов

Android приложение за теоретична подготовка на кандидат-ловци по Програмата от Приложение № 4 към чл. 12, ал. 2 от ППЗЛОД.

- 8 раздела, 103 теми с уроци
- 205 тестови въпроса с обяснения
- Изпит-симулация: 104 въпроса по раздели (чл. 16а ППЗЛОД), 90 минути, праг 80 верни
- Работи офлайн, minSdk 24 (Android 7.0+)

## Съдържание
Уроците и въпросите са в `content/` (обикновен текст). След промяна:

    python3 tools/build_content.py .

## Компилиране
    ./gradlew assembleRelease      # APK: app/build/outputs/apk/release/app-release.apk
    ./gradlew testDebugUnitTest    # тестове + снимки на екраните в screenshots/

Ключът за подписване не е в хранилището. За подписан release създайте `keystore.properties` в основната папка с `storeFile`, `storePassword`, `keyAlias` и `keyPassword`; без него release се сглобява неподписан.

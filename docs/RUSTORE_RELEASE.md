# Подготовка «КиберЗапись» к RuStore

Документ описывает локальную подготовку release-файла. Публикация выполняется владельцем аккаунта вручную. Не отправляйте keystore, пароли подписи, `.env`, JWT secret, SMTP-пароль или RuStore Service Token в GitHub.

## 1. Что должно быть готово

- публичный HTTPS-домен API, например `kiber-zapis.ru`, с A-записью на VPS;
- работающие `https://ВАШ_ДОМЕН/health` и API по адресу `https://ВАШ_ДОМЕН/api/v1/`;
- PostgreSQL backup и проверка восстановления на отдельной базе;
- главный менеджер с уникальным паролем;
- SMTP для восстановления пароля, проверенный на тестовом аккаунте;
- аккаунт разработчика RuStore и приложение с package name `com.kiberzapis.app`;
- Push-проект RuStore, Project ID и Service Token;
- опубликованная по HTTPS политика конфиденциальности с реквизитами фактического оператора данных;
- проверка на реальных устройствах, включая Android 13+ и устройство с поддержкой RuStore Push.

Production API уже использует `https://kiber-zapis.ru/api/v1/`; этот же адрес задан по умолчанию для debug и release. Домен, A-запись и HTTPS через Let’s Encrypt уже настроены. Перед публикацией повторно проверьте health, актуальную серверную версию и работу API с новым applicationId.

## 2. Домен и HTTPS

Для текущего VPS домен `kiber-zapis.ru`, A-запись, Nginx и сертификат Let’s Encrypt уже настроены. При переносе на другой сервер обновите A-запись в панели reg.ru, дождитесь доступности DNS и повторно настройте Nginx и Certbot по `server/README.md`.

Проверки:

```bash
curl --fail https://kiber-zapis.ru/health
curl -i https://kiber-zapis.ru/api/v1/sync/bootstrap
```

Первый запрос должен вернуть успешный health-ответ. Второй без токена должен вернуть `401`, а не ошибку DNS, TLS или таймаут. Замените домен на собственный. Не отключайте проверку сертификата и не используйте публичный HTTP для реальных аккаунтов.

## 3. Release-ключ

Создайте отдельный upload/release key на своём компьютере. Пример:

```bash
keytool -genkeypair -v \
  -keystore "$HOME/private/kiberzapis.keystore" \
  -alias kiberzapis \
  -keyalg RSA -keysize 3072 -validity 10000
```

Храните резервную копию keystore и пароли в менеджере паролей. Потеря ключа может помешать обновлениям. Проверьте отпечаток:

```bash
keytool -list -v \
  -keystore "$HOME/private/kiberzapis.keystore" \
  -alias kiberzapis
```

SHA-256-отпечаток этой подписи укажите в Push-проекте RuStore. Если в Console используется другая схема подписи релиза, сверьтесь с актуальными требованиями Console и зарегистрируйте требуемый отпечаток.

## 4. Сборка AAB

В команде ниже секреты передаются только через окружение текущего терминала. Не сохраняйте их в `build.gradle.kts`, README или Git history. Вместо переменных окружения поддерживаются одноимённые `-P`-свойства; если `kiberzapis.keystore` находится в корне проекта, `KIBERZAPIS_KEYSTORE_FILE` можно не передавать.

```bash
read -rsp 'Keystore password: ' KIBERZAPIS_KEYSTORE_PASSWORD; echo
read -rsp 'Key password: ' KIBERZAPIS_KEY_PASSWORD; echo
export KIBERZAPIS_KEYSTORE_PASSWORD KIBERZAPIS_KEY_PASSWORD
export KIBERZAPIS_KEYSTORE_FILE="$HOME/private/kiberzapis.keystore"
export KIBERZAPIS_KEY_ALIAS=kiberzapis

./gradlew clean bundleRelease \
  -PRUSTORE_PROJECT_ID=ВАШ_PROJECT_ID
```

Результат:

```text
app/build/outputs/bundle/release/app-release.aab
```

Если переменные подписи не заданы, Gradle может собрать неподписанный release-файл — такой файл нельзя считать готовым к публикации. Проверьте подпись и содержимое:

```bash
jarsigner -verify -verbose -certs app/build/outputs/bundle/release/app-release.aab
unzip -l app/build/outputs/bundle/release/app-release.aab | head
```

Для установки на тестовое устройство также можно собрать подписанный APK:

```bash
./gradlew assembleRelease \
  -PRUSTORE_PROJECT_ID=ВАШ_PROJECT_ID
```

APK будет в `app/build/outputs/apk/release/`. Основной формат загрузки в RuStore выбирайте по актуальным правилам Console; проект поддерживает сборку AAB.

## 5. RuStore Push

1. В Console создайте Push-проект для `com.kiberzapis.app`.
2. Зарегистрируйте SHA-256-отпечаток фактической release-подписи.
3. Project ID передайте в Android через `-PRUSTORE_PROJECT_ID=...`.
4. Service Token запишите только в `server/.env` как `RUSTORE_SERVICE_TOKEN`.
5. На сервере установите `RUSTORE_PUSH_ENABLED=true` и перезапустите API.
6. Войдите на поддерживаемом устройстве, разрешите уведомления и проверьте, что device token сохранён.
7. Отправьте тест по `server/docs/RUSTORE_PUSH.md`, проверьте каналы `lessons`, `cyberons`, `reviews`, нажатие и переход после повторного входа.

Не включайте test mode в release: в проекте `RUSTORE_PUSH_TEST_MODE` для release принудительно равен `false`.

## 6. Политика конфиденциальности и карточка приложения

Используйте `docs/PRIVACY_POLICY.md` как исходный шаблон, а не как готовый юридический документ. Замените все placeholders, проверьте фактические сроки хранения, оператора, адрес сервера и порядок удаления данных. Опубликуйте документ по публичному HTTPS URL без авторизации.

Подготовьте для карточки:

- название и понятное описание без неподтверждённых обещаний;
- актуальные скриншоты release-версии;
- иконку и категорию;
- ссылку на политику конфиденциальности;
- контакты поддержки;
- возрастные и иные характеристики по форме Console;
- сведения о сборе данных, соответствующие реальному поведению приложения и сервера.

Приложение работает с данными несовершеннолетних, поэтому до публикации необходимо отдельно проверить правовые требования, согласия законных представителей и актуальные правила RuStore. Сам по себе шаблон политики не подтверждает соответствие законодательству.

## 7. Контрольная проверка перед загрузкой

- версия `versionCode` увеличена относительно предыдущей публикации;
- `applicationId` остаётся `com.kiberzapis.app`;
- в release задан ваш HTTPS URL и правильный Project ID;
- release подписан вашим ключом, тестовый режим Push выключен;
- нет demo-аккаунтов, тестовых людей и учебных занятий;
- вход, восстановление пароля, записи, отмена, профиль и ролевые разделы проверены на устройствах;
- офлайн показывает только ранее сохранённый кэш и не выполняет изменения;
- push получен, нажатие открывает разрешённый экран, после logout токен очищен на сервере;
- политика конфиденциальности и контакты поддержки открываются публично;
- сохранены проверенные backup, keystore и контрольные суммы релизных файлов.

Загрузку, отправку на модерацию и публикацию выполняйте только после собственной проверки в RuStore Console.

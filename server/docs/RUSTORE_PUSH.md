# RuStore Push для КиберЗаписи

Android использует RuStore Push SDK 7.5.0. Бэкенд отправляет сообщения через API `messages:send`. HTTP 200 и тело `{}` подтверждают приём запроса RuStore. Доставку на телефон и показ в шторке проверяйте отдельно.

[Отправка push через API](https://www.rustore.ru/help/sdk/push-notifications/send-push-notifications) · [Интеграция Android SDK 7.5.0](https://www.rustore.ru/help/sdk/push-notifications/kotlin-java/7-5-0)

## 1. Настройка сервера и Android

В настройках проекта в RuStore Console проверьте пакет `com.kiberzapis.app` и SHA-256 сертификата сборки, установленной на телефоне. В `server/.env` задайте:

```dotenv
RUSTORE_PUSH_ENABLED=true
RUSTORE_PROJECT_ID=Lu6oJ394uZjcfRSQJfqFaX1jjUvJtnSF
RUSTORE_SERVICE_TOKEN=ВАШ_СЕРВИСНЫЙ_ТОКЕН
RUSTORE_PUSH_BASE_URL=https://vkpns.rustore.ru
```

Пересоберите и запустите API из каталога `server`:

```bash
chmod 600 .env
docker compose up -d --build api
```

Соберите Android с тем же Project ID и настройками подписи из [инструкции для release](../../docs/RUSTORE_RELEASE.md):

```bash
bash gradlew assembleRelease -PRUSTORE_PROJECT_ID=Lu6oJ394uZjcfRSQJfqFaX1jjUvJtnSF
```

В release тестовый режим выключен. Для проверки через API в debug также оставьте `RUSTORE_PUSH_TEST_MODE=false`. В тестовом режиме SDK выдаёт тестовый токен, который работает только с локальной отправкой через SDK. Если Project ID пуст, приложение пропускает инициализацию SDK.

Установите обновлённый APK перед проверкой автопушей. Для показа сообщений в формате `data` получателю нужна сборка с обновлённым `KiberzapisMessagingService`. При входе приложение получает актуальный токен и отправляет его в `PUT /api/v1/devices/push-token` (ожидается HTTP 204). `onNewToken` отправляет новый токен при его смене. В `users.device_token` хранится один токен, поэтому вход на втором устройстве тем же аккаунтом может заменить токен первого.

## 2. Минимальный запрос через curl

Для запуска в Bash понадобится `jq`. Подставьте **текущий SDK-токен телефона** после входа в приложение. Сервисный токен вводится отдельно и передаётся только в заголовке авторизации.

```bash
RUSTORE_PROJECT_ID='Lu6oJ394uZjcfRSQJfqFaX1jjUvJtnSF'
read -rsp 'Сервисный токен RuStore: ' RUSTORE_SERVICE_TOKEN
printf '\n'
read -rsp 'Токен устройства: ' RUSTORE_DEVICE_TOKEN
printf '\n'

jq -nc --arg token "$RUSTORE_DEVICE_TOKEN" \
  '{message:{token:$token,notification:{title:"КиберЗапись",body:"Проверка RuStore Push"}}}' |
curl --silent --show-error --fail-with-body --include \
  "https://vkpns.rustore.ru/v1/projects/${RUSTORE_PROJECT_ID}/messages:send" \
  -H "Authorization: Bearer ${RUSTORE_SERVICE_TOKEN}" \
  -H 'Content-Type: application/json' \
  --data-binary @-

unset RUSTORE_SERVICE_TOKEN RUSTORE_DEVICE_TOKEN
```

Здесь `notification` показывает SDK. Без явного `channel_id` используется канал `lessons`, заданный в манифесте и созданный в `Application.onCreate()`.

## 3. Формат автопуша

Ktor передаёт `message.token` и строковую карту `message.data` с заголовком, текстом, каналом и параметрами перехода. Например:

```json
{
  "message": {
    "token": "ТОКЕН_УСТРОЙСТВА",
    "data": {
      "title": "Новая запись на занятие",
      "body": "Место подтверждено",
      "channel": "lessons",
      "route": "lessons",
      "lessonId": "123"
    }
  }
}
```

В этом проекте запрос с прежним блоком `android.notification` получал `400 INVALID_ARGUMENT`. При доставке сообщения с `data` сервис приложения публикует его через `NotificationManager`. Переход открывается через существующий обработчик `kiberzapis://notification`.

| Канал Android | События | Маршрут и параметр |
|---|---|---|
| `lessons` | Новая запись преподавателю, продвижение из листа ожидания, напоминания | `lessons`, `lessonId` |
| `cyberons` | Начисление и списание киберонов родителю | `progress`, `childId` |
| `reviews` | Ответ преподавателя родителю | `reviews`, `reviewId` |

Настройки событий получателя учитываются через `PUT /api/v1/notification-settings`. Показ также зависит от разрешения Android и настроек конкретного канала.

## 4. Сквозная проверка автопуша

1. **Устройство.** На Android 13 войдите в обновлённую КиберЗапись под преподавателем. Разрешите уведомления приложения и проверьте, что канал «Занятия» включён. Откройте RuStore, проверьте авторизацию и разрешение на фоновую работу именно для RuStore. После входа проверьте HTTP 204 для регистрации токена преподавателя.
2. **Ручная проверка.** Отправьте минимальный push из раздела 2. Ожидаются HTTP 200, запись `Получен push: … показ через SDK=true` в Logcat и уведомление в канале «Занятия».
3. **Событие.** На другом устройстве или в другой сессии войдите как родитель и запишите ребёнка на занятие этого преподавателя. Проверьте, что у преподавателя в приложении включены уведомления о занятиях. Ожидается задание `NEW_BOOKING` в `notification_jobs`.
4. **Сервер.** Дождитесь очередного прохода планировщика (интервал 15 минут). Ожидаются статус `SENT`, значение `sent_at` и запись `RuStore принял push job …` в серверном логе. При `FAILED` проверьте `last_error`. У заданий с окончательным `4xx` новый тест запускайте новым событием. `429` и временные сбои обрабатываются повторными попытками.
5. **Шторка.** Сверните КиберЗапись кнопкой «Домой» и повторите тест новым событием. В Logcat ожидаются `Получен push: … показ через SDK=false` и `Уведомление передано Android: канал lessons`. В шторке откройте уведомление и проверьте переход к занятию. Повторите на открытом приложении и с заблокированным экраном, затем проверьте остальные каналы. Для проверки фона оставьте приложения без принудительной остановки в настройках Android.

```bash
docker compose logs --tail=100 api
docker compose exec db psql -U kiberzapis -d kiberzapis \
  -c "SELECT id, type, status, attempts, send_at, sent_at, last_error FROM notification_jobs ORDER BY id DESC LIMIT 20;"
adb logcat -s KiberzapisPush
```

Если есть `SENT`, а callback отсутствует, проверьте текущий токен, инициализацию SDK, режим `testMode=false`, доступность дистрибьютора и его фоновую работу. Если callback есть, проверьте сообщения о разрешении и канале в Logcat. Токены держите вне логов и скриншотов.

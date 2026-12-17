# КиберЗапись Server

Серверная часть Android-приложения КиберЗапись: Ktor 3, PostgreSQL 16, Exposed, Flyway, JWT и RuStore Push API. Исходный код рассчитан на Java 17.

## Что реализовано

- вход по email или телефону, Argon2id-хэши паролей;
- access JWT на 15 минут и rotating refresh-token на 30 дней;
- проверка активной серверной сессии при каждом защищённом запросе;
- роли `PARENT`, `TEACHER`, `MANAGER`, блокировка и мягкое удаление пользователей;
- профиль, смена пароля, уникальные email/телефон;
- восстановление пароля по одноразовому шестизначному коду из email, HMAC-хэши и rate limiting;
- дети, группы трёх возрастных категорий, темы, занятия и кабинет `1`;
- запись с транзакционной проверкой мест, лист ожидания и автоматическое продвижение;
- оценки, посещаемость, неизменяемый журнал киберонов с idempotency key;
- отзывы и ответы, PDF-ссылки для преподавателей и менеджеров;
- RuStore device token, настройки трёх каналов и очередь уведомлений;
- напоминания за 24 часа и 1 час, повторные попытки отправки;
- общий `GET /api/v1/sync/bootstrap` для атомарного обновления Room-кэша Android.

Сервер является источником истины. Изменения требуют сети; офлайн-режим Android только читает ранее сохранённый кэш. Android-клиент уже использует Retrofit/OkHttp, защищённые access/refresh tokens и серверный репозиторий.

## Локальный запуск без Docker

Нужны Java 17, Gradle 8.9 и PostgreSQL 14+.

1. Создайте базу и пользователя PostgreSQL.
2. Скопируйте `.env.example` в `.env`, задайте секреты и экспортируйте переменные в окружение.
3. Из корня репозитория выполните:

```bash
bash gradlew -p server test
bash gradlew -p server run
```

Автоматического демо-наполнения нет. При первом запуске создаётся только главный менеджер из конфигурации. Старые данные не удаляются при старте: для явной очистки существует отдельный защищённый скрипт, описанный ниже.

## Развёртывание на VPS reg.ru, Ubuntu 24.04

Ниже предполагается, что проект будет находиться в `/opt/kiberzapis`, а домен `kiber-zapis.ru` направлен A-записью на IP сервера. Замените домен на свой.

### 1. Подготовка системы

Выполняйте команды под root или через `sudo`:

```bash
apt update && apt upgrade -y
apt install -y ca-certificates curl git ufw nginx certbot python3-certbot-nginx
install -m 0755 -d /etc/apt/keyrings
curl -fsSL https://download.docker.com/linux/ubuntu/gpg -o /etc/apt/keyrings/docker.asc
chmod a+r /etc/apt/keyrings/docker.asc
echo "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.asc] https://download.docker.com/linux/ubuntu $(. /etc/os-release && echo $VERSION_CODENAME) stable" > /etc/apt/sources.list.d/docker.list
apt update
apt install -y docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin
ufw allow OpenSSH
ufw allow 'Nginx Full'
ufw --force enable
```

Не закрывайте SSH до проверки нового подключения в отдельном терминале.

### 2. Загрузка проекта

Если репозиторий уже опубликован на GitHub:

```bash
git clone ВАШ_РЕПОЗИТОРИЙ /opt/kiberzapis
cd /opt/kiberzapis/server
```

Либо скопируйте каталог `server` с локального компьютера через `scp` и перейдите в него. Не загружайте локальный `.env`, keystore или другие секреты в Git.

### 3. Конфигурация

```bash
cp .env.example .env
openssl rand -hex 32
```

Вставьте сгенерированную строку в `JWT_SECRET`, затем отредактируйте `.env`:

```bash
nano .env
chmod 600 .env
```

Обязательно замените `DB_PASSWORD`, `JWT_SECRET`, email/телефон и уникальный `MANAGER_INITIAL_PASSWORD`. Главный менеджер создаётся только при отсутствии других активных менеджеров. После первого входа рекомендуется сменить начальный пароль через профиль. Новые аккаунты создаёт менеджер, публичной регистрации в API нет.

### 4. Запуск и проверка

```bash
docker compose up -d --build
docker compose ps
docker compose logs --tail=100 api
curl --fail http://127.0.0.1:8080/health
```

Ожидаемый ответ health содержит `"status":"ok"`. Контейнер слушает только `127.0.0.1`; PostgreSQL не публикует порт наружу.

### 5. Восстановление пароля по email

Для отправки кодов настройте отдельный почтовый ящик и пароль приложения SMTP. Не используйте основной пароль почты. Пример для SSL-порта 465:

```dotenv
MAIL_ENABLED=true
SMTP_HOST=smtp.yandex.ru
SMTP_PORT=465
SMTP_USERNAME=robot@example.ru
SMTP_PASSWORD=ПАРОЛЬ_ПРИЛОЖЕНИЯ_SMTP
SMTP_FROM=robot@example.ru
SMTP_FROM_NAME=КиберЗапись
SMTP_STARTTLS=false
SMTP_SSL=true
```

`MAIL_ENABLED=false` полностью выключает SMTP-отправку. В `SMTP_FROM` указывайте только адрес вида `robot@example.ru`, без «Имя <email>». `SMTP_FROM_NAME` задаёт отдельное отображаемое имя отправителя; если оставить его пустым, From будет сформирован только из email. Для порта 587 обычно нужны `SMTP_STARTTLS=true` и `SMTP_SSL=false`. После изменения `.env` выполните `docker compose up -d --build api`. Проверьте восстановление на отдельном тестовом аккаунте. Сервер намеренно возвращает одинаковый ответ для существующего и неизвестного email, не печатает код и SMTP-пароль в лог. Если SMTP выключен или письмо не отправлено, универсальный HTTP-ответ сохраняется, а ошибка доступна только администратору в логах.

### 6. HTTPS через Nginx

Создайте `/etc/nginx/sites-available/kiberzapis-api`:

```nginx
server {
    listen 80;
    server_name kiber-zapis.ru;

    client_max_body_size 2m;

    location / {
        proxy_pass http://127.0.0.1:8080;
        proxy_http_version 1.1;
        proxy_set_header Host $host;
        proxy_set_header X-Forwarded-Proto $scheme;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
    }
}
```

Активируйте конфигурацию и выпустите сертификат:

```bash
ln -s /etc/nginx/sites-available/kiberzapis-api /etc/nginx/sites-enabled/kiberzapis-api
nginx -t && systemctl reload nginx
certbot --nginx -d kiber-zapis.ru
curl --fail https://kiber-zapis.ru/health
```

В Android production API уже используется по умолчанию. Его также можно передать явно при сборке: `./gradlew assembleRelease -PKIBERONE_SERVER_URL=https://kiber-zapis.ru/api/v1/`. Домен `kiber-zapis.ru` и HTTPS через Let’s Encrypt уже настроены для текущего развёртывания. Не используйте незашифрованный HTTP для реальных аккаунтов.

## Обновление

```bash
cd /opt/kiberzapis
git pull
cd server
bash ./scripts/backup.sh
docker compose up -d --build
docker compose logs --tail=100 api
curl --fail http://127.0.0.1:8080/health
```

Flyway применяет новые миграции при старте. Не меняйте уже применённые файлы миграций: добавляйте `V2__...sql`, `V3__...sql` и т. д.

## Резервные копии

Запуск из каталога `server` под пользователем, имеющим доступ к Docker и `/var/backups`:

```bash
sudo bash ./scripts/backup.sh
```

Скрипт создаёт сжатый `pg_dump`, SHA-256 и хранит копии 14 дней. Каталог можно передать аргументом. Проверка копии:

```bash
gzip -t /var/backups/kiberzapis/ДАТА/kiberzapis.sql.gz
sha256sum -c /var/backups/kiberzapis/ДАТА/SHA256SUMS
```

Восстановление останавливает API и перезаписывает содержимое базы. Сначала сохраните текущую копию и проверьте файл на отдельной базе. Пример для явно выбранной production-базы:

```bash
docker compose stop api
gzip -dc /путь/к/копии/kiberzapis.sql.gz | docker compose exec -T db psql -U kiberzapis -d kiberzapis
docker compose start api
```

Перед таким восстановлением база должна быть пустой либо должна быть осознанно пересоздана администратором. Автоматического удаления данных скрипт не выполняет.

Для ежедневной копии добавьте root-crontab (`sudo crontab -e`):

```cron
17 3 * * * cd /opt/kiberzapis/server && bash ./scripts/backup.sh >> /var/log/kiberzapis-backup.log 2>&1
```

## Одноразовая очистка production-данных

Скрипт `scripts/reset-production-data.sh` удаляет всех пользователей, кроме активного главного менеджера из `MANAGER_EMAIL`, а также детей, группы, темы, занятия, записи, оценки, операции, отзывы, методички, push-задания, восстановления и серверные сессии. Пароль главного менеджера не меняется. Это отдельная операция: она не запускается при старте или обновлении.

Сначала проверьте `.env` и работу `scripts/backup.sh`. Затем вручную выполните:

```bash
cd /opt/kiberzapis/server
bash ./scripts/reset-production-data.sh
```

Скрипт требует ввести точную фразу `УДАЛИТЬ ВСЕ ДАННЫЕ KIBERZAPIS`, создаёт резервную копию до удаления и выполняет изменения в одной транзакции. После очистки все пользователи, включая главного менеджера, должны войти заново. Для автоматизации можно передать фразу через `KIBERZAPIS_RESET_CONFIRMATION`, но делать это в публичных командах или истории shell не рекомендуется.

## RuStore Push

По умолчанию отправка выключена. После создания проекта в RuStore Console задайте `RUSTORE_PUSH_ENABLED=true`, `RUSTORE_PROJECT_ID` и `RUSTORE_SERVICE_TOKEN`, затем выполните `docker compose up -d`. Service Token нельзя помещать в Android, Git или ответы API. Подробности и тестовый `curl`: `docs/RUSTORE_PUSH.md`.

## Проверки и ограничения

`src/test` содержит unit-тест Argon2id и интеграционные HTTP-сценарии с Embedded PostgreSQL: миграции, пустой начальный bootstrap, вход, дубликат телефона, лист ожидания, продвижение, оценка, идемпотентность, отзывы, блокировка, refresh/logout и полный цикл восстановления пароля. В recovery-сценарии проверяются HMAC-хранение кода, сохранение неверной попытки, одноразовый reset-token, отзыв старых сессий и очистка device token. Внешние SMTP и RuStore API автоматически не вызываются.

Android-клиент подключён к API через Retrofit/OkHttp: вход, rotating refresh, серверные операции и Room-кэш реализованы. В исходниках также находятся RuStore Push SDK, системные каналы, разрешение Android 13+ и ролевые переходы по нажатию на уведомление. Это не заменяет проверку на реальном VPS и поддерживаемом устройстве с вашими Project ID, Service Token и release-подписью.

# HTTP API v1

Базовый URL: `/api/v1`. Запросы и ответы — JSON. Дата и время — ISO 8601; внутри хранится UTC, для занятий Android использует `Europe/Moscow`. Дата рождения — `YYYY-MM-DD`. На Android дата отображается как `ДД.ММ.ГГГГ`.

## Авторизация

| Метод | Путь | Доступ | Назначение |
|---|---|---|---|
| POST | `/auth/login` | Все | `{identifier,password}`; identifier — email или телефон |
| POST | `/auth/refresh` | Все | Ротация refresh-token; старый токен сразу недействителен |
| POST | `/auth/recovery/request` | Все | `{email}`; одинаковый ответ для существующего и неизвестного email |
| POST | `/auth/recovery/verify` | Все | `{email,code}`; шестизначный код, возвращает `{resetToken,expiresAt}` |
| POST | `/auth/recovery/reset` | Все | `{resetToken,newPassword}`; меняет пароль и отзывает все сессии |
| GET | `/auth/me` | Вошедший | Текущий пользователь |
| POST | `/auth/logout` | Вошедший | Отзыв сессии и device token |
| PUT | `/devices/push-token` | Вошедший | `{deviceToken}` из RuStore Push SDK |

После login/refresh Android передаёт `Authorization: Bearer ACCESS_TOKEN`. Refresh-token сохраняется только в защищённом хранилище клиента; в PostgreSQL находится его SHA-256-хэш.

Код восстановления и reset-token действуют по 10 минут по умолчанию. В БД хранятся только их HMAC-SHA-256-хэши. Повторная отправка разрешена не чаще одного раза в 60 секунд; действуют лимиты 5 запросов на email и 10 запросов с IP в час, а также 5 неверных попыток ввода. Reset-token одноразовый. Для реальной отправки писем нужен настроенный SMTP; при `MAIL_ENABLED=false` код наружу не отправляется и в лог не печатается.

## Пользователи и настройки

| Метод | Путь | Доступ | Назначение |
|---|---|---|---|
| GET | `/users?role=&status=&query=` | Manager | Список аккаунтов |
| POST | `/users` | Manager | Создание родителя, преподавателя или менеджера |
| PATCH | `/users/{id}` | Manager | ФИО, контакты, роль, блокировка, сброс пароля |
| DELETE | `/users/{id}` | Manager | Мягкое удаление и отзыв сессий |
| PATCH | `/profile` | Все роли | ФИО, телефон, bio, experience, wishes; для нового пароля нужен текущий |
| GET/PUT | `/notification-settings` | Вошедший | Каналы lessons/cyberons/reviews |

Регистрации нет. При смене/сбросе пароля, блокировке и смене роли серверные сессии отзываются.

## Дети и учебный каталог

| Метод | Путь | Доступ | Назначение |
|---|---|---|---|
| GET/POST | `/children` | Вошедший / Parent, Manager | Список по правам / добавление ребёнка |
| GET/PATCH/DELETE | `/children/{id}` | По правам | Карточка, редактирование, мягкое удаление |
| GET | `/groups`, `/topics`, `/teachers` | Вошедший | Справочники |
| POST/PATCH/DELETE | `/groups...`, `/topics...` | Manager | Управление справочниками |
| GET/POST | `/lessons` | Вошедший / Teacher, Manager | Фильтры from,to,groupId,teacherId,status / создание |
| GET/PATCH/DELETE | `/lessons/{id}` | Вошедший / Teacher, Manager | Карточка и изменение своего занятия |
| GET/POST | `/materials` | Teacher, Manager | Список и добавление PDF-ссылки |
| PATCH/DELETE | `/materials/{id}` | Teacher, Manager | Изменение своей методички |

Возрастные категории: `JUNIOR` (6–9), `MIDDLE` (10–12), `SENIOR` (13–14). Группу ребёнку назначает только менеджер. У направления группы в API нет.

## Записи, успеваемость и отзывы

| Метод | Путь | Доступ | Назначение |
|---|---|---|---|
| GET/POST | `/bookings` | По правам / Parent, Manager | Список / запись; статус назначает сервер |
| POST | `/bookings/{id}/cancel` | Parent, Manager | Отмена и продвижение первого ожидающего |
| GET | `/children/{id}/progress` | По правам | Ребёнок, баланс, оценки, операции, записи |
| GET | `/children/{id}/grades` | По правам | Оценки ребёнка |
| PUT | `/lessons/{lessonId}/children/{childId}/grade` | Teacher, Manager | Создание/обновление оценки и посещаемости |
| GET/POST | `/children/{id}/transactions` | По правам / Teacher, Manager | Журнал / начисление или списание |
| GET | `/reviews?teacherId=` | Вошедший | Отзывы по правам |
| POST | `/teachers/{id}/reviews` | Parent | Новый отзыв |
| PATCH/DELETE | `/reviews/{id}` | Владелец, Manager | Изменение/удаление |
| PUT | `/reviews/{id}/reply` | Teacher, Manager | Ответ родителю |
| GET | `/sync/bootstrap` | Вошедший | Полный разрешённый снимок для Room |

Родитель отменяет активную запись не позднее чем за четыре часа; ожидание можно отменить в любое время. Менеджер ограничен только бизнес-состоянием записи. Для киберонов обязателен уникальный `idempotencyKey`; операции не редактируются, исправление выполняется обратной операцией.

## Примеры

```bash
curl https://kiber-zapis.ru/api/v1/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"identifier":"parent@example.ru","password":"ВАШ_ПАРОЛЬ"}'
```

```bash
curl https://kiber-zapis.ru/api/v1/bookings \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"lessonId":10,"childId":3}'
```

Ошибка имеет единый вид:

```json
{
  "code": "VALIDATION_ERROR",
  "message": "Описание ошибки",
  "fieldErrors": {"phone": "Описание ошибки"}
}
```

Типовые HTTP-статусы: 400 — валидация, 401 — вход/сессия, 403 — роль или чужой объект, 404 — не найдено, 409 — дубликат или бизнес-конфликт.

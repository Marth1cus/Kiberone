# Разрешения Android

| Разрешение | Источник и назначение |
|---|---|
| `android.permission.INTERNET` | Приложение. Авторизация и синхронизация по HTTPS, сетевой обмен Push SDK. |
| `android.permission.POST_NOTIFICATIONS` | Приложение. Системное согласие на показ уведомлений на Android 13 и новее. Основные кабинеты доступны при отказе. |
| `android.permission.ACCESS_NETWORK_STATE` | Зависимости. Определение доступности сети. |
| `android.permission.WAKE_LOCK` | Зависимости. Кратковременное выполнение фоновых задач WorkManager и Push SDK. |
| `android.permission.RECEIVE_BOOT_COMPLETED` | Зависимости. Повторное планирование фоновой работы после перезагрузки. |
| `android.permission.FOREGROUND_SERVICE` | Зависимости. Поддержка фоновых задач, для которых Android требует foreground service. |
| `com.kiberzapis.app.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` | AndroidX. Внутреннее разрешение уровня подписи для регистрации приёмников. |

Манифест Release запрещает незашифрованный HTTP и резервное копирование. Разрешений на местоположение, файлы, контакты, камеру, микрофон и SMS в объединённом манифесте нет. Декларацию в Консоли сверяйте со списком, показанным после загрузки APK. [Безопасность данных и разрешения](https://www.rustore.ru/help/developers/publishing-and-verifying-apps/app-publication#безопасность-данных-пользователя)

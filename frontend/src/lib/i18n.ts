import i18n from "i18next";
import { initReactI18next } from "react-i18next";

// Translation resources
const resources = {
  en: {
    translation: {
      // Login Page
      login: {
        title: "Login",
        welcomeBack: "Welcome back, {{greeting}}!",
        signInPrompt: "Sign in to your account to continue.",
        autoLoggingIn: "Signing you in...",
        username: "Username",
        usernamePlaceholder: "Enter your username",
        password: "Password",
        passwordPlaceholder: "Password",
        rememberMe: "Remember me",
        lostPassword: "Lost password?",
        lostPasswordDialog: {
          title: "Password Reset",
          message:
            "To reset your password, please contact your system administrator. They will provide you with a secure password reset link.",
          close: "Close",
        },
        signIn: "Sign in",
        signingIn: "Signing in...",
        invalidCredentials: "Invalid username or password",
        sessionExpired: "Your session has expired, please login again",
        activationSuccess: "Password set successfully! Please login with your new password.",
      },
      // Activation Page
      activation: {
        title: "Set Your Password",
        subtitle: "Enter your new password below",
        validating: "Validating your link...",
        noToken: "No activation token provided",
        invalidToken: "This link is invalid or has expired",
        contactAdmin: "Please contact your system administrator for a new link.",
        welcome: "Welcome, {{greeting}}!",
        password: "Password",
        passwordPlaceholder: "Enter your password",
        confirmPassword: "Confirm Password",
        confirmPasswordPlaceholder: "Re-enter your password",
        setPassword: "Set Password",
        settingPassword: "Setting password...",
      },
      // Profile Page (formerly Settings)
      profile: {
        profile: {
          title: "My Profile",
          subtitle: "View and manage your profile information",
          greeting: "Greeting",
          greetingPlaceholder: "Enter your greeting",
          language: "Language",
          languagePlaceholder: "Select language",
          localeExample: "Example: {{example}}",
          save: "Save Profile",
          saving: "Saving...",
          updateSuccess: "Profile updated successfully",
          loading: "Loading profile...",
        },
        changePassword: {
          title: "Change Password",
          subtitle: "Update your password",
          currentPassword: "Current Password",
          currentPasswordPlaceholder: "Enter current password",
          newPassword: "New Password",
          newPasswordPlaceholder: "Enter new password",
          confirmPassword: "Confirm New Password",
          confirmPasswordPlaceholder: "Re-enter new password",
          change: "Change Password",
          changing: "Changing...",
          changeSuccess: "Password changed successfully",
        },
      },
      // Settings Page (operational settings like tags)
      settings: {
        tags: {
          title: "Tags",
          subtitle: "View tags used in your time log entries",
          noTags: "No tags found in your time log entries",
          table: {
            tag: "Tag",
            count: "Entries",
            isLegacy: "Is legacy?",
            isLegacyTooltip:
              "Legacy tags are still visible on historical entries, but not available for selection when editing.",
          },
          actions: {
            markAsLegacy: "Mark as legacy",
            removeFromLegacy: "Remove legacy mark",
          },
          yes: "Yes",
        },
        preferences: {
          title: "Preferences",
          subtitle: "Manage your personal preferences",
          startOfWeek: "Start of Week",
          startOfWeekDescription: "Choose which day should be considered the first day of the week",
          save: "Save Preferences",
          saving: "Saving...",
          updateSuccess: "Preferences updated successfully",
          weekDays: {
            MONDAY: "Monday",
            TUESDAY: "Tuesday",
            WEDNESDAY: "Wednesday",
            THURSDAY: "Thursday",
            FRIDAY: "Friday",
            SATURDAY: "Saturday",
            SUNDAY: "Sunday",
          },
        },
        goals: {
          title: "Goals Management",
          subtitle: "Define daily and weekly time goals",
          description:
            "This feature helps you observe how much time you planned to spend and compare it with recorded work.",
          save: "Save Goals",
          discard: "Discard Changes",
          saving: "Saving...",
          updateSuccess: "Goals settings updated successfully",
          dailyGoal: {
            title: "Daily goal",
            subtitle: "Enable a daily time target",
            description: "Applies to every day where at least one time log entry is recorded.",
            goalHours: "Goal hours",
            goalMinutes: "Goal minutes",
            typicalBreaks: {
              title: "Typical time breaks",
              description: "Manage time intervals that usually interrupt your tracked day.",
              add: "Add Break",
              empty: "No breaks configured yet.",
              table: {
                from: "From",
                to: "To",
                actions: "Actions",
              },
            },
          },
          weeklyGoal: {
            title: "Weekly goal",
            subtitle: "Enable a weekly time target",
            description: "Tracks your planned working time across selected working days.",
            goalHours: "Goal hours",
            goalMinutes: "Goal minutes",
            workingDays: {
              title: "Working days",
              description: "Choose which days are used for weekly goal estimates.",
              placeholder: "Select working days",
            },
          },
        },
        import: {
          title: "Import Data",
          subtitle: "Import data from other applications or previous export",
          source: "Source",
          sourcePlaceholder: "Select import source",
          aionifyExport: "Aionify Export",
          togglTimer: "Toggl Timer",
          notImplemented: "Not yet implemented, will come later",
          togglInstructions: [
            "Login to your Toggl account",
            "Go to Reports / Detailed",
            "Select Description, Tags and Time | Date columns",
            "Select the timeframe",
            "Click export",
          ],
          selectFile: "Select CSV File",
          startImport: "Start Import",
          importing: "Importing...",
          timezoneNote: "Note: Date and time will be interpreted in your current timezone ({{timezone}}).",
          importSuccess:
            "Successfully imported {{imported}} record(s). {{duplicates}} duplicate(s) detected and skipped.",
          invalidFormat:
            "Invalid CSV format. Please check the instructions and ensure the CSV has the correct columns and format.",
        },
        apiToken: {
          title: "API Access Tokens",
          subtitle: "Create a separate token for each integration, so that access can be revoked independently",
          noTokens: "You have no API tokens yet. Create one below to enable API access.",
          tokenLabel: "API token {{name}}",
          createdAt: "Created {{date}}",
          newTokenLabel: "New token",
          newTokenDescription: "Name the token after the integration that will use it.",
          newTokenPlaceholder: "e.g. GitHub integration",
          create: "Create Token",
          creating: "Creating...",
          regenerate: "Re-generate",
          delete: "Delete",
          tokenCopied: "API token copied to clipboard",
          createSuccess: 'API token "{{name}}" created successfully',
          regenerateSuccess: 'API token "{{name}}" regenerated successfully',
          deleteSuccess: 'API token "{{name}}" deleted successfully',
          openApiSchemaLink: "View OpenAPI Schema",
          deleteConfirm: {
            title: "Delete API Token",
            message:
              'Are you sure you want to delete the API token "{{name}}"? Integrations using this token will lose access immediately.',
            confirm: "Delete",
            cancel: "Cancel",
          },
        },
      },
      // Host bridge (OS-specific wrappers)
      hostBridge: {
        tokenConsent: {
          title: "Allow app access?",
          message:
            'The app hosting Aionify requests access to your account as "{{name}}". Approving creates a dedicated API token "{{name}}" with full access to your time tracking data. You can revoke it at any time in Settings.',
          approve: "Allow",
          approving: "Creating token...",
          reject: "Deny",
        },
      },
      // Time Logs Page
      timeLogs: {
        previousWeek: "Previous Week",
        nextWeek: "Next Week",
        today: "Today",
        yesterday: "Yesterday",
        currentEntry: {
          title: "What are you working on?",
          workingOnTitle: "Currently working on",
          placeholder: "Enter log entry description...",
          edit: "Edit",
          save: "Save",
          cancel: "Cancel",
          editTitle: "Edit Time Log Entry",
          titleLabel: "Title",
          startTimeLabel: "Start Time",
          endTimeLabel: "End Time",
          dateLabel: "Date",
          timeLabel: "Time",
        },
        tags: {
          addNewPlaceholder: "Add new tag...",
          noTags: "No tags yet. Add tags above to create them.",
        },
        datePicker: {
          apply: "Apply",
          cancel: "Cancel",
          timeLabel: "Time",
        },
        start: "Start",
        starting: "Starting...",
        stop: "Stop",
        stopping: "Stopping...",
        delete: "Delete",
        deleting: "Deleting...",
        edit: "Edit",
        startFromEntry: "Start",
        startedAt: "Started at",
        duration: "Duration",
        totalDuration: "Total",
        weeklyTotal: "Weekly total",
        dailyGoal: {
          achievement: "Goal achievement: {{percent}}%",
          estimatedCompletion: "Estimated completion: {{time}}",
          met: "Daily goal met",
        },
        weeklyGoal: {
          achievement: "Weekly goal achievement: {{percent}}%",
          estimatedCompletion: "Estimated goal completion on {{day}}",
          estimatedOvertime: "Estimated overtime {{duration}} on {{day}}",
          actualOvertime: "Weekly overtime: {{duration}}",
          insufficient: "Not enough planned working time to reach weekly goal. Missing {{duration}}.",
          met: "Weekly goal met",
        },
        inProgress: "in progress",
        differentDayWarning: "This entry finishes on another day - {{date}}",
        overlapWarning: "This entry overlaps with '{{title}}'",
        noEntries: "No time log entries for this week",
        timezoneHint: "Times shown in {{timezone}}",
        deleteDialog: {
          title: "Delete Time Log Entry",
          message: "Are you sure you want to delete this time log entry? This action cannot be undone.",
          confirm: "Delete",
          cancel: "Cancel",
        },
        success: {
          started: "Time log entry started",
          stopped: "Time log entry stopped",
          deleted: "Time log entry deleted",
        },
        errors: {
          titleRequired: "Please enter a log entry description",
        },
        groupedEntry: {
          count: "{{count}} entries",
          expand: "Expand to see all entries",
          collapse: "Collapse",
        },
        validation: {
          mustBeAfter: "Time must be after start time",
          mustBeBefore: "Time must be before end time",
        },
        autocomplete: {
          noResults: "No matching entries found",
          lastStarted: "Last started: {{time}}",
          tags: "Tags: {{tags}}",
        },
      },
      // Portal Pages
      portal: {
        admin: {
          users: {
            deleteSuccess: "User deleted successfully",
            createUser: "Create User",
            listTitle: "Users List",
            table: {
              username: "Username",
              greeting: "Greeting",
              type: "Type",
              actions: "Actions",
              admin: "Admin",
              regularUser: "Regular User",
              edit: "Edit",
              delete: "Delete",
              noUsers: "No users found",
            },
            deleteConfirm: {
              title: "Delete User",
              message: "Are you sure you want to delete user {{userName}}? This action cannot be undone.",
              confirm: "Delete",
              cancel: "Cancel",
            },
            pagination: {
              showing: "Showing {{start}} to {{end}} of {{total}} users",
              previous: "Previous",
              next: "Next",
              page: "Page {{page}} of {{total}}",
            },
            create: {
              back: "Back to Users",
              username: "Username",
              usernamePlaceholder: "Enter username",
              greeting: "Greeting",
              greetingPlaceholder: "Enter user's greeting name",
              userType: "User Type",
              regularUser: "Regular User",
              admin: "Administrator",
              create: "Create User",
              creating: "Creating...",
              createSuccess:
                "User created successfully! Share the activation link below with the user to allow them to set their password.",
            },
            edit: {
              back: "Back to Users",
              usernameSection: "Username",
              username: "Username",
              usernamePlaceholder: "Enter username",
              save: "Save Changes",
              saving: "Saving...",
              updateSuccess: "User updated successfully",
              userInfo: "User Information",
              greeting: "Greeting",
              userType: "User Type",
              profileNote:
                "Note: User profile settings (greeting, language, locale) are managed by the user in their personal settings page.",
              activationSection: "Account Activation",
              activationUrl: "Activation URL",
              activationNote:
                "Share this URL with the user to allow them to set their password or reset their account.",
              regenerateToken: "Regenerate Activation Token",
              regenerating: "Regenerating...",
              generating: "Generating...",
              tokenRegenerated: "Activation token regenerated successfully",
              noActivationToken: "No valid activation token exists for this user.",
              generateToken: "Generate Activation Token",
              limitations: "Limitations",
              noTypeChange:
                "User type (admin/regular user) cannot be changed. To change user type, delete the user and create a new account.",
              noPasswordChange:
                "Passwords for other users cannot be changed. Use the activation token to allow users to set their own password.",
            },
          },
        },
      },
      // Navigation
      nav: {
        menu: "Menu",
        settings: "Settings",
        profile: "Profile",
        logout: "Logout",
        timeEntry: "Time Log",
        tags: "Tags",
        calendar: "Calendar",
        reports: "Reports",
        users: "Users",
      },
      // Languages
      languages: {
        en: "English",
        uk: "Ukrainian (Українська)",
      },
      // Locales
      locales: {
        "en-US": "English (United States)",
        "en-GB": "English (United Kingdom)",
        "en-AU": "English (Australia)",
        "en-CA": "English (Canada)",
        "uk-UA": "Ukrainian (Ukraine)",
        "de-DE": "German (Germany)",
        "de-AT": "German (Austria)",
        "de-CH": "German (Switzerland)",
        "fr-FR": "French (France)",
        "fr-CA": "French (Canada)",
        "fr-BE": "French (Belgium)",
        "fr-CH": "French (Switzerland)",
        "es-ES": "Spanish (Spain)",
        "es-MX": "Spanish (Mexico)",
        "es-AR": "Spanish (Argentina)",
        "it-IT": "Italian (Italy)",
        "it-CH": "Italian (Switzerland)",
        "pt-BR": "Portuguese (Brazil)",
        "pt-PT": "Portuguese (Portugal)",
        "nl-NL": "Dutch (Netherlands)",
        "nl-BE": "Dutch (Belgium)",
        "pl-PL": "Polish (Poland)",
        "ru-RU": "Russian (Russia)",
        "ja-JP": "Japanese (Japan)",
        "zh-CN": "Chinese (China)",
        "zh-TW": "Chinese (Taiwan)",
        "ko-KR": "Korean (South Korea)",
      },
      // Validation errors
      validation: {
        greetingBlank: "Greeting cannot be blank",
        greetingTooLong: "Greeting cannot exceed 255 characters",
        localeRequired: "Language is required",
        currentPasswordRequired: "Current password is required",
        newPasswordRequired: "New password is required",
        passwordsDoNotMatch: "Passwords do not match",
        currentPasswordIncorrect: "Current password is incorrect",
        passwordTooLong: "Password cannot exceed 50 characters",
        passwordTooShort: "Use at least 12 characters for your new password",
        usernameBlank: "Username cannot be blank",
        usernameTooLong: "Username cannot exceed 255 characters",
      },
      // Common
      common: {
        error: "An error occurred",
        loading: "Loading...",
      },
      // Error codes for API errors
      errorCodes: {
        INVALID_CREDENTIALS: "Invalid username or password",
        USER_NOT_AUTHENTICATED: "User not authenticated",
        USER_NOT_FOUND: "User not found",
        INVALID_LOCALE: "Invalid locale format",
        GREETING_BLANK: "Greeting cannot be blank",
        GREETING_TOO_LONG: "Greeting cannot exceed 255 characters",
        LANGUAGE_NOT_SUPPORTED: "Language must be either 'en' (English) or 'uk' (Ukrainian)",
        CURRENT_PASSWORD_EMPTY: "Current password cannot be empty",
        NEW_PASSWORD_EMPTY: "New password cannot be empty",
        PASSWORD_TOO_LONG: "Password cannot exceed 50 characters",
        CURRENT_PASSWORD_INCORRECT: "Current password is incorrect",
        INVALID_TOKEN: "Invalid or expired activation token",
        RATE_LIMIT_EXCEEDED: "Too many attempts. Please try again later.",
        USERNAME_ALREADY_EXISTS: "Username already exists",
        CANNOT_DELETE_SELF: "Cannot delete your own user account",
        INVALID_PAGE: "Page must be non-negative",
        INVALID_SIZE: "Size must be between 1 and 100",
        ACTIVE_ENTRY_EXISTS: "Cannot start a new log entry while another is active",
        ENTRY_NOT_FOUND: "Time log entry not found",
        ENTRY_ALREADY_STOPPED: "Log entry is already stopped",
        START_TIME_IN_FUTURE: "Start time cannot be in the future",
        END_TIME_IN_FUTURE: "End time cannot be in the future",
        END_TIME_REQUIRED: "End time is required for stopped entries",
        END_TIME_BEFORE_START_TIME: "End time must be after start time",
        INVALID_TIMESTAMP_FORMAT: "Invalid timestamp format",
        INVALID_START_OF_WEEK: "Invalid start of week",
        INVALID_DAILY_GOAL: "Invalid daily goal",
        INVALID_TYPICAL_BREAK: "Invalid typical break",
        INVALID_CSV_FORMAT: "Invalid CSV format. Please check the instructions.",
        IMPORT_FAILED: "Import failed. Please try again.",
        API_TOKEN_NOT_FOUND: "API token not found",
        API_TOKEN_NAME_REQUIRED: "Token name is required",
        API_TOKEN_NAME_TOO_LONG: "Token name cannot exceed 100 characters",
        API_TOKEN_NAME_ALREADY_EXISTS: "An API token with this name already exists",
        API_TOKEN_LIMIT_REACHED: "You have reached the maximum number of API tokens",
        START_TIME_AFTER_END_TIME: "Start time must be before end time",
        ENTRY_IS_ACTIVE: "Cannot update end time for active entry",
      },
    },
  },
  uk: {
    translation: {
      // Login Page
      login: {
        title: "Вхід",
        welcomeBack: "З поверненням, {{greeting}}!",
        signInPrompt: "Увійдіть до свого облікового запису, щоб продовжити.",
        autoLoggingIn: "Вхід до системи...",
        username: "Ім'я користувача",
        usernamePlaceholder: "Введіть ім'я користувача",
        password: "Пароль",
        passwordPlaceholder: "Пароль",
        rememberMe: "Запам'ятати мене",
        lostPassword: "Забули пароль?",
        lostPasswordDialog: {
          title: "Скидання пароля",
          message:
            "Щоб скинути пароль, зверніться до системного адміністратора. Він надасть вам безпечне посилання для скидання пароля.",
          close: "Закрити",
        },
        signIn: "Увійти",
        signingIn: "Вхід...",
        invalidCredentials: "Невірне ім'я користувача або пароль",
        sessionExpired: "Ваш сеанс закінчився, будь ласка, увійдіть знову",
        activationSuccess: "Пароль успішно встановлено! Будь ласка, увійдіть з новим паролем.",
      },
      // Activation Page
      activation: {
        title: "Встановіть пароль",
        subtitle: "Введіть новий пароль нижче",
        validating: "Перевірка посилання...",
        noToken: "Токен активації не надано",
        invalidToken: "Це посилання недійсне або закінчилося",
        contactAdmin: "Будь ласка, зверніться до системного адміністратора для отримання нового посилання.",
        welcome: "Ласкаво просимо, {{greeting}}!",
        password: "Пароль",
        passwordPlaceholder: "Введіть пароль",
        confirmPassword: "Підтвердіть пароль",
        confirmPasswordPlaceholder: "Введіть пароль ще раз",
        setPassword: "Встановити пароль",
        settingPassword: "Встановлення пароля...",
      },
      // Profile Page (formerly Settings)
      profile: {
        profile: {
          title: "Мій профіль",
          subtitle: "Перегляд та керування інформацією профілю",
          greeting: "Привітання",
          greetingPlaceholder: "Введіть привітання",
          language: "Мова",
          languagePlaceholder: "Оберіть мову",
          localeExample: "Приклад: {{example}}",
          save: "Зберегти профіль",
          saving: "Збереження...",
          updateSuccess: "Профіль успішно оновлено",
          loading: "Завантаження профілю...",
        },
        changePassword: {
          title: "Зміна пароля",
          subtitle: "Оновіть свій пароль",
          currentPassword: "Поточний пароль",
          currentPasswordPlaceholder: "Введіть поточний пароль",
          newPassword: "Новий пароль",
          newPasswordPlaceholder: "Введіть новий пароль",
          confirmPassword: "Підтвердіть новий пароль",
          confirmPasswordPlaceholder: "Введіть новий пароль ще раз",
          change: "Змінити пароль",
          changing: "Зміна...",
          changeSuccess: "Пароль успішно змінено",
        },
      },
      // Settings Page (operational settings like tags)
      settings: {
        tags: {
          title: "Теги",
          subtitle: "Перегляд тегів у ваших записах часу",
          noTags: "Теги не знайдено у ваших записах часу",
          table: {
            tag: "Тег",
            count: "Записи",
            isLegacy: "Застарілий?",
            isLegacyTooltip:
              "Застарілі теги все ще видимі в історичних записах, але недоступні для вибору під час редагування.",
          },
          actions: {
            markAsLegacy: "Позначити як застарілий",
            removeFromLegacy: "Зняти позначку застарілого",
          },
          yes: "Так",
        },
        preferences: {
          title: "Налаштування",
          subtitle: "Керуйте вашими особистими налаштуваннями",
          startOfWeek: "Початок тижня",
          startOfWeekDescription: "Виберіть, який день вважається першим днем тижня",
          save: "Зберегти налаштування",
          saving: "Збереження...",
          updateSuccess: "Налаштування успішно оновлено",
          weekDays: {
            MONDAY: "Понеділок",
            TUESDAY: "Вівторок",
            WEDNESDAY: "Середа",
            THURSDAY: "Четвер",
            FRIDAY: "П'ятниця",
            SATURDAY: "Субота",
            SUNDAY: "Неділя",
          },
        },
        goals: {
          title: "Керування цілями",
          subtitle: "Визначайте щоденні та тижневі цілі часу",
          description:
            "Ця функція допомагає краще спостерігати за бажаним часом, який ви планували витратити, і порівнювати його з фактично записаною роботою.",
          save: "Зберегти цілі",
          discard: "Скасувати зміни",
          saving: "Збереження...",
          updateSuccess: "Налаштування цілей успішно оновлено",
          dailyGoal: {
            title: "Щоденна ціль",
            subtitle: "Увімкнути щоденну ціль часу",
            description: "Застосовується до кожного дня, у якому записано принаймні один запис часу.",
            goalHours: "Години цілі",
            goalMinutes: "Хвилини цілі",
            typicalBreaks: {
              title: "Типові перерви",
              description: "Керуйте часовими інтервалами, які зазвичай переривають ваш відстежуваний день.",
              add: "Додати перерву",
              empty: "Перерви ще не налаштовані.",
              table: {
                from: "Від",
                to: "До",
                actions: "Дії",
              },
            },
          },
          weeklyGoal: {
            title: "Тижнева ціль",
            subtitle: "Увімкнути тижневу ціль часу",
            description: "Відстежує запланований робочий час у вибрані робочі дні.",
            goalHours: "Години цілі",
            goalMinutes: "Хвилини цілі",
            workingDays: {
              title: "Робочі дні",
              description: "Виберіть дні, які враховуються у тижневій цілі.",
              placeholder: "Виберіть робочі дні",
            },
          },
        },
        import: {
          title: "Імпорт даних",
          subtitle: "Імпорт даних з інших додатків або попереднього експорту",
          source: "Джерело",
          sourcePlaceholder: "Оберіть джерело імпорту",
          aionifyExport: "Експорт Aionify",
          togglTimer: "Toggl Timer",
          notImplemented: "Ще не реалізовано, з'явиться пізніше",
          togglInstructions: [
            "Увійдіть до вашого облікового запису Toggl",
            "Перейдіть до Звіти / Детальні",
            "Виберіть колонки Опис, Теги та Час | Дата",
            "Виберіть часовий діапазон",
            "Натисніть експорт",
          ],
          selectFile: "Виберіть CSV файл",
          startImport: "Почати імпорт",
          importing: "Імпорт...",
          timezoneNote: "Примітка: Дата та час будуть інтерпретовані у вашому поточному часовому поясі ({{timezone}}).",
          importSuccess:
            "Успішно імпортовано {{imported}} запис(ів). {{duplicates}} дублікат(ів) виявлено та пропущено.",
          invalidFormat:
            "Невірний формат CSV. Будь ласка, перевірте інструкції та переконайтеся, що CSV має правильні колонки та формат.",
        },
        apiToken: {
          title: "API токени доступу",
          subtitle: "Створюйте окремий токен для кожної інтеграції, щоб мати змогу відкликати доступ незалежно",
          noTokens: "У вас ще немає API токенів. Створіть токен нижче, щоб увімкнути доступ до API.",
          tokenLabel: "API токен {{name}}",
          createdAt: "Створено {{date}}",
          newTokenLabel: "Новий токен",
          newTokenDescription: "Назвіть токен за інтеграцією, яка буде його використовувати.",
          newTokenPlaceholder: "наприклад, інтеграція з GitHub",
          create: "Створити токен",
          creating: "Створення...",
          regenerate: "Перегенерувати",
          delete: "Видалити",
          tokenCopied: "API токен скопійовано до буфера обміну",
          createSuccess: "API токен «{{name}}» успішно створено",
          regenerateSuccess: "API токен «{{name}}» успішно перегенеровано",
          deleteSuccess: "API токен «{{name}}» успішно видалено",
          openApiSchemaLink: "Переглянути OpenAPI схему",
          deleteConfirm: {
            title: "Видалити API токен",
            message:
              "Ви впевнені, що хочете видалити API токен «{{name}}»? Інтеграції, які використовують цей токен, одразу втратять доступ.",
            confirm: "Видалити",
            cancel: "Скасувати",
          },
        },
      },
      // Host bridge (OS-specific wrappers)
      hostBridge: {
        tokenConsent: {
          title: "Надати доступ застосунку?",
          message:
            "Застосунок, у якому відкрито Aionify, запитує доступ до вашого облікового запису як «{{name}}». Якщо ви погодитесь, буде створено окремий API токен «{{name}}» з повним доступом до ваших даних обліку часу. Ви можете відкликати його будь-коли в налаштуваннях.",
          approve: "Дозволити",
          approving: "Створення токена...",
          reject: "Відхилити",
        },
      },
      // Time Logs Page
      timeLogs: {
        previousWeek: "Попередній тиждень",
        nextWeek: "Наступний тиждень",
        today: "Сьогодні",
        yesterday: "Вчора",
        currentEntry: {
          title: "Над чим ви працюєте?",
          workingOnTitle: "Зараз працюємо над",
          placeholder: "Введіть опис запису...",
          edit: "Редагувати",
          save: "Зберегти",
          cancel: "Скасувати",
          editTitle: "Редагувати запис часу",
          titleLabel: "Назва",
          startTimeLabel: "Час початку",
          endTimeLabel: "Час закінчення",
          dateLabel: "Дата",
          timeLabel: "Час",
        },
        tags: {
          addNewPlaceholder: "Додати новий тег...",
          noTags: "Тегів ще немає. Додайте теги вище, щоб їх створити.",
        },
        datePicker: {
          apply: "Застосувати",
          cancel: "Скасувати",
          timeLabel: "Час",
        },
        start: "Почати",
        starting: "Починаємо...",
        stop: "Зупинити",
        stopping: "Зупиняємо...",
        delete: "Видалити",
        deleting: "Видалення...",
        edit: "Редагувати",
        startFromEntry: "Почати",
        startedAt: "Почато о",
        duration: "Тривалість",
        totalDuration: "Всього",
        weeklyTotal: "Всього за тиждень",
        dailyGoal: {
          achievement: "Досягнення цілі: {{percent}}%",
          estimatedCompletion: "Орієнтовне завершення: {{time}}",
          met: "Денну ціль досягнуто",
        },
        weeklyGoal: {
          achievement: "Досягнення тижневої цілі: {{percent}}%",
          estimatedCompletion: "Орієнтовне досягнення цілі у {{day}}",
          estimatedOvertime: "Орієнтовний понаднормовий час {{duration}} у {{day}}",
          actualOvertime: "Тижневий понаднормовий час: {{duration}}",
          insufficient: "Недостатньо запланованого робочого часу для тижневої цілі. Бракує {{duration}}.",
          met: "Тижневу ціль досягнуто",
        },
        inProgress: "виконується",
        differentDayWarning: "Цей запис закінчується в інший день - {{date}}",
        overlapWarning: "Цей запис перетинається з '{{title}}'",
        noEntries: "Немає записів часу для цього тижня",
        timezoneHint: "Час показано у {{timezone}}",
        deleteDialog: {
          title: "Видалити запис часу",
          message: "Ви впевнені, що хочете видалити цей запис часу? Цю дію неможливо скасувати.",
          confirm: "Видалити",
          cancel: "Скасувати",
        },
        success: {
          started: "Запис часу почато",
          stopped: "Запис часу зупинено",
          deleted: "Запис часу видалено",
        },
        errors: {
          titleRequired: "Будь ласка, введіть опис запису",
        },
        groupedEntry: {
          count: "{{count}} записів",
          expand: "Розгорнути для перегляду всіх записів",
          collapse: "Згорнути",
        },
        validation: {
          mustBeAfter: "Час має бути після часу початку",
          mustBeBefore: "Час має бути перед часом закінчення",
        },
        autocomplete: {
          noResults: "Відповідних записів не знайдено",
          lastStarted: "Останній старт: {{time}}",
          tags: "Теги: {{tags}}",
        },
      },
      // Portal Pages
      portal: {
        admin: {
          users: {
            deleteSuccess: "Користувача успішно видалено",
            createUser: "Створити користувача",
            listTitle: "Список користувачів",
            table: {
              username: "Ім'я користувача",
              greeting: "Привітання",
              type: "Тип",
              actions: "Дії",
              admin: "Адміністратор",
              regularUser: "Звичайний користувач",
              edit: "Редагувати",
              delete: "Видалити",
              noUsers: "Користувачів не знайдено",
            },
            deleteConfirm: {
              title: "Видалити користувача",
              message: "Ви впевнені, що хочете видалити користувача {{userName}}? Цю дію неможливо скасувати.",
              confirm: "Видалити",
              cancel: "Скасувати",
            },
            pagination: {
              showing: "Показано {{start}} - {{end}} з {{total}} користувачів",
              previous: "Попередня",
              next: "Наступна",
              page: "Сторінка {{page}} з {{total}}",
            },
            create: {
              back: "Назад до користувачів",
              username: "Ім'я користувача",
              usernamePlaceholder: "Введіть ім'я користувача",
              greeting: "Привітання",
              greetingPlaceholder: "Введіть привітання користувача",
              userType: "Тип користувача",
              regularUser: "Звичайний користувач",
              admin: "Адміністратор",
              create: "Створити користувача",
              creating: "Створення...",
              createSuccess:
                "Користувача успішно створено! Поділіться посиланням для активації нижче з користувачем, щоб дозволити йому встановити пароль.",
            },
            edit: {
              back: "Назад до користувачів",
              usernameSection: "Ім'я користувача",
              username: "Ім'я користувача",
              usernamePlaceholder: "Введіть ім'я користувача",
              save: "Зберегти зміни",
              saving: "Збереження...",
              updateSuccess: "Користувача успішно оновлено",
              userInfo: "Інформація користувача",
              greeting: "Привітання",
              userType: "Тип користувача",
              profileNote:
                "Примітка: Налаштування профілю (привітання, мова, локаль) керуються користувачем на сторінці особистих налаштувань.",
              activationSection: "Активація облікового запису",
              activationUrl: "URL активації",
              activationNote:
                "Поділіться цим URL з користувачем, щоб дозволити йому встановити пароль або скинути обліковий запис.",
              regenerateToken: "Згенерувати токен активації знову",
              regenerating: "Генерація...",
              generating: "Генерація...",
              tokenRegenerated: "Токен активації успішно згенеровано знову",
              noActivationToken: "Для цього користувача не існує дійсного токена активації.",
              generateToken: "Згенерувати токен активації",
              limitations: "Обмеження",
              noTypeChange:
                "Тип користувача (адміністратор/звичайний користувач) не може бути змінений. Щоб змінити тип користувача, видаліть користувача та створіть новий обліковий запис.",
              noPasswordChange:
                "Паролі інших користувачів не можуть бути змінені. Використовуйте токен активації, щоб дозволити користувачам встановити власний пароль.",
            },
          },
        },
      },
      // Navigation
      nav: {
        menu: "Меню",
        settings: "Налаштування",
        profile: "Профіль",
        logout: "Вийти",
        timeEntry: "Журнал часу",
        tags: "Теги",
        calendar: "Календар",
        reports: "Звіти",
        users: "Користувачі",
      },
      // Languages
      languages: {
        en: "Англійська (English)",
        uk: "Українська",
      },
      // Locales
      locales: {
        "en-US": "Англійська (США)",
        "en-GB": "Англійська (Велика Британія)",
        "en-AU": "Англійська (Австралія)",
        "en-CA": "Англійська (Канада)",
        "uk-UA": "Українська (Україна)",
        "de-DE": "Німецька (Німеччина)",
        "de-AT": "Німецька (Австрія)",
        "de-CH": "Німецька (Швейцарія)",
        "fr-FR": "Французька (Франція)",
        "fr-CA": "Французька (Канада)",
        "fr-BE": "Французька (Бельгія)",
        "fr-CH": "Французька (Швейцарія)",
        "es-ES": "Іспанська (Іспанія)",
        "es-MX": "Іспанська (Мексика)",
        "es-AR": "Іспанська (Аргентина)",
        "it-IT": "Італійська (Італія)",
        "it-CH": "Італійська (Швейцарія)",
        "pt-BR": "Португальська (Бразилія)",
        "pt-PT": "Португальська (Португалія)",
        "nl-NL": "Голландська (Нідерланди)",
        "nl-BE": "Голландська (Бельгія)",
        "pl-PL": "Польська (Польща)",
        "ru-RU": "Російська (Росія)",
        "ja-JP": "Японська (Японія)",
        "zh-CN": "Китайська (Китай)",
        "zh-TW": "Китайська (Тайвань)",
        "ko-KR": "Корейська (Південна Корея)",
      },
      // Validation errors
      validation: {
        greetingBlank: "Привітання не може бути порожнім",
        greetingTooLong: "Привітання не може перевищувати 255 символів",
        localeRequired: "Мова обов'язкова",
        currentPasswordRequired: "Поточний пароль обов'язковий",
        newPasswordRequired: "Новий пароль обов'язковий",
        passwordsDoNotMatch: "Паролі не співпадають",
        currentPasswordIncorrect: "Поточний пароль невірний",
        passwordTooLong: "Пароль не може перевищувати 50 символів",
        passwordTooShort: "Новий пароль має містити щонайменше 12 символів",
        usernameBlank: "Ім'я користувача не може бути порожнім",
        usernameTooLong: "Ім'я користувача не може перевищувати 255 символів",
      },
      // Common
      common: {
        error: "Сталася помилка",
        loading: "Завантаження...",
      },
      // Error codes for API errors
      errorCodes: {
        INVALID_CREDENTIALS: "Невірне ім'я користувача або пароль",
        USER_NOT_AUTHENTICATED: "Користувач не автентифікований",
        USER_NOT_FOUND: "Користувача не знайдено",
        INVALID_LOCALE: "Невірний формат локалі",
        GREETING_BLANK: "Привітання не може бути порожнім",
        GREETING_TOO_LONG: "Привітання не може перевищувати 255 символів",
        LANGUAGE_NOT_SUPPORTED: "Мова має бути 'en' (англійська) або 'uk' (українська)",
        CURRENT_PASSWORD_EMPTY: "Поточний пароль не може бути порожнім",
        NEW_PASSWORD_EMPTY: "Новий пароль не може бути порожнім",
        PASSWORD_TOO_LONG: "Пароль не може перевищувати 50 символів",
        CURRENT_PASSWORD_INCORRECT: "Поточний пароль невірний",
        INVALID_TOKEN: "Недійсний або застарілий токен активації",
        RATE_LIMIT_EXCEEDED: "Забагато спроб. Будь ласка, спробуйте пізніше.",
        USERNAME_ALREADY_EXISTS: "Ім'я користувача вже існує",
        CANNOT_DELETE_SELF: "Неможливо видалити власний обліковий запис",
        INVALID_PAGE: "Сторінка має бути невід'ємною",
        INVALID_SIZE: "Розмір має бути між 1 і 100",
        ACTIVE_ENTRY_EXISTS: "Неможливо почати новий запис, поки інший активний",
        ENTRY_NOT_FOUND: "Запис часу не знайдено",
        ENTRY_ALREADY_STOPPED: "Запис вже зупинено",
        START_TIME_IN_FUTURE: "Час початку не може бути в майбутньому",
        END_TIME_IN_FUTURE: "Час закінчення не може бути в майбутньому",
        END_TIME_REQUIRED: "Час закінчення обов'язковий для зупинених записів",
        END_TIME_BEFORE_START_TIME: "Час закінчення має бути після часу початку",
        INVALID_TIMESTAMP_FORMAT: "Невірний формат часової мітки",
        INVALID_START_OF_WEEK: "Невірний початок тижня",
        INVALID_DAILY_GOAL: "Невірна щоденна ціль",
        INVALID_TYPICAL_BREAK: "Невірна типова перерва",
        INVALID_CSV_FORMAT: "Невірний формат CSV. Будь ласка, перевірте інструкції.",
        IMPORT_FAILED: "Імпорт не вдався. Будь ласка, спробуйте ще раз.",
        API_TOKEN_NOT_FOUND: "API токен не знайдено",
        API_TOKEN_NAME_REQUIRED: "Назва токена обов'язкова",
        API_TOKEN_NAME_TOO_LONG: "Назва токена не може перевищувати 100 символів",
        API_TOKEN_NAME_ALREADY_EXISTS: "API токен з такою назвою вже існує",
        API_TOKEN_LIMIT_REACHED: "Ви досягли максимальної кількості API токенів",
        START_TIME_AFTER_END_TIME: "Час початку має бути перед часом закінчення",
        ENTRY_IS_ACTIVE: "Неможливо оновити час закінчення для активного запису",
      },
    },
  },
};

// Get saved language or detect browser language
const getSavedLanguage = (): string | null => {
  try {
    return localStorage.getItem("aionify_language");
  } catch {
    return null;
  }
};

const detectBrowserLanguage = (): string => {
  const browserLang = navigator.language.split("-")[0]; // Get language code without region
  const supportedLanguages = Object.keys(resources);
  return supportedLanguages.includes(browserLang) ? browserLang : "en";
};

const initialLanguage = getSavedLanguage() || detectBrowserLanguage();

i18n.use(initReactI18next).init({
  resources,
  lng: initialLanguage,
  fallbackLng: "en",
  interpolation: {
    escapeValue: false, // React already escapes values
  },
});

// Helper functions for language management
export const saveLanguagePreference = (languageCode: string) => {
  try {
    localStorage.setItem("aionify_language", languageCode);
  } catch (error) {
    console.error("Failed to save language preference:", error);
  }
};

export const initializeLanguage = async (languageCode: string) => {
  saveLanguagePreference(languageCode);
  await i18n.changeLanguage(languageCode);
};

// Helper function to translate error codes
export const translateErrorCode = (errorCode: string | undefined): string => {
  if (!errorCode) {
    return i18n.t("common.error");
  }

  const translationKey = `errorCodes.${errorCode}`;
  const translated = i18n.t(translationKey);

  // If translation key not found, return the fallback
  return translated === translationKey ? i18n.t("common.error") : translated;
};

export default i18n;

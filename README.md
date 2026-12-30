# Aionify

Self-hosted time tracking application for individuals.

## Screenshots

### Login
![Login Page](docs/images/login-page.png)

### Time Tracking
Track your time with an intuitive interface showing active tasks and weekly view grouped by days.

![Time Logs Page](docs/images/time-logs-page.png)

### Settings
Manage personal preferences, daily and weekly goals, tag usage statistics, data imports, and your API access token.

![Settings Page](docs/images/settings-page.png)

### User Profile
Manage your profile, language preferences, and password.

![Profile Page](docs/images/profile-page.png)

### User Management (Admin)
Manage users, create accounts, and handle activation tokens.

![User Management](docs/images/user-management-page.png)

## Features

### For Regular Users

- **Time Tracking**
  - Start, stop, and continue time entries
  - Edit existing time entries (title, start/end times, tags)
  - Inline title editing with popover
  - Delete time entries
  - View current active entry with live duration
  - Automatic prevention of overlapping entries

- **Time Log Management**
  - Weekly and daily view of time entries
  - Week navigation with customizable start day
  - Grouped display by day with daily totals
  - Weekly summary with total hours tracked

- **Tags and Organization**
  - Add multiple tags to time entries
  - View tag usage statistics
  - Mark tags as legacy to hide from suggestions
  - Tag-based filtering and organization

- **Smart Features**
  - Autocomplete suggestions based on previous entries
  - Intelligent search across entry titles and tags
  - Copy title and tags from previous entries

- **Data Import**
  - Import time entries from Toggl CSV exports
  - Automatic timezone handling during import

- **Personalization**
  - Customizable user greeting
  - Multi-language support (English and Ukrainian)
  - Configurable locale for date and time formatting (many regional variants)
  - Configurable start of week (any day of the week)
  - Daily time goals with typical break planning and current-day progress visualization
  - Weekly time goals with configurable working days
  - Dark mode compatible UI
  - Remember me option for persistent login sessions
  - Self-service password change from profile page

- **API Integration**
  - Multiple named API access tokens, revocable independently (e.g. one per integration)
  - Full programmatic access via REST API
  - Start tagged time entries from API integrations and OS wrappers
  - Real-time event stream of time entry changes for integrations
  - Rate limiting protection

- **OS Wrapper Support**
  - Host bridge for native apps embedding Aionify (menu bar, tray, mobile shells)
  - Login state notifications and in-app navigation for wrappers
  - API token provisioning for wrappers with explicit user consent

- **Browser Integrations**
  - First-party Chromium extension for time tracking directly from Jira issue breadcrumbs
  - Tampermonkey scripts for GitHub issues and pull requests
  - Tampermonkey scripts for Jira issues
  - Automatic time tracking start/stop from web pages
  - Smart metadata linking to issues/PRs

### For Administrators

- **All Regular User Features**
- **User Management**
  - Create new user accounts with secure activation tokens
  - View all users in the system with pagination
  - Edit user usernames
  - Delete user accounts (except own admin account)
  - Prevent self-deletion for security

- **User Onboarding**
  - Secure activation token system (10-day expiration)
  - Password sign-in throttled by account and client address; logout and password recovery revoke browser sessions
  - Regenerate activation tokens for users
  - Password reset via token regeneration
  - Automatic default admin user creation on first startup

- **System Administration**
  - Admin portal access
  - User role management (admin vs regular users)
  - System security monitoring

## Quick Start

See [Deployment Guide](docs/deployment.md) for production deployment instructions.

See [Development Setup](docs/development.md) to build, test, and update dependencies.

## Documentation

- [Deployment Guide](docs/deployment.md) - How to deploy and configure the application
- [Administration Guide](docs/administration.md) - User management and administration
- [Public API Guide](docs/public-api.md) - Programmatic access via REST API
- [Browser Integrations Guide](docs/browser-integrations.md) - Chromium extension for Jira and Tampermonkey scripts for GitHub and Jira
- [OS Wrappers Guide](docs/os-wrappers.md) - Building native apps that host Aionify
- [Internationalization Guide](docs/i18n.md) - Working with translations
- [Development Setup](docs/development.md) - Local builds, checks, and dependency maintenance
- [Agents Instructions](AGENTS.md) - Development guidelines

## License

Apache License 2.0

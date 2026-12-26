package com.nehal.todolist.i18n

/** Every piece of text the app shows, in one place, for each language. */
data class UiStrings(
    val appName: String,
    val pendingSection: String,
    val completedSection: String,
    val noPending: String,
    val noCompleted: String,
    val addTaskTitle: String,
    val editTaskTitle: String,
    val taskHint: String,
    val save: String,
    val cancel: String,
    val delete: String,
    val restore: String,
    val complete: String,
    val add: String,
    val clearCompleted: String,
    val switchLanguage: String,
    val languageTitle: String,
    val themeTitle: String,
    val themeLight: String,
    val themeDark: String,
    val themeSystem: String,
    val widgetEmpty: String,
    val widgetAddDescription: String,
    val quickAddTitle: String,
    val actionFailed: String,
    val confirmDeletion: String,
    val deleteTaskConfirmation: String,
    val clearCompletedConfirmation: String,
)

enum class AppLanguage(val tag: String) {
    ENGLISH("en"),
    URDU("ur");

    /** Urdu is written right to left. */
    val isRtl: Boolean get() = this == URDU

    companion object {
        fun fromTag(tag: String?): AppLanguage = entries.firstOrNull { it.tag == tag } ?: ENGLISH
    }
}

object Strings {

    val english = UiStrings(
        appName = "To-Do List",
        pendingSection = "Pending",
        completedSection = "Completed",
        noPending = "No pending tasks. Tap + to add one.",
        noCompleted = "No completed tasks yet.",
        addTaskTitle = "New task",
        editTaskTitle = "Edit task",
        taskHint = "What needs doing?",
        save = "Save",
        cancel = "Cancel",
        delete = "Delete",
        restore = "Restore",
        complete = "Mark as done",
        add = "Add",
        clearCompleted = "Clear completed",
        switchLanguage = "اردو",
        languageTitle = "Language",
        themeTitle = "Theme",
        themeLight = "Light",
        themeDark = "Dark",
        themeSystem = "System",
        widgetEmpty = "No tasks",
        widgetAddDescription = "Add a new task",
        quickAddTitle = "Add a task",
        actionFailed = "The change could not be saved. Please try again.",
        confirmDeletion = "Confirm deletion",
        deleteTaskConfirmation = "Delete this task? This cannot be undone.",
        clearCompletedConfirmation = "Delete all completed tasks? This cannot be undone.",
    )

    val urdu = UiStrings(
        appName = "کام کی فہرست",
        pendingSection = "باقی کام",
        completedSection = "مکمل شدہ کام",
        noPending = "کوئی کام باقی نہیں۔ نیا کام شامل کرنے کے لیے + دبائیں۔",
        noCompleted = "ابھی کوئی کام مکمل نہیں ہوا۔",
        addTaskTitle = "نیا کام",
        editTaskTitle = "کام میں ترمیم",
        taskHint = "کیا کرنا ہے؟",
        save = "محفوظ کریں",
        cancel = "منسوخ کریں",
        delete = "حذف کریں",
        restore = "واپس لائیں",
        complete = "مکمل کریں",
        add = "شامل کریں",
        clearCompleted = "مکمل شدہ سب حذف کریں",
        switchLanguage = "English",
        languageTitle = "زبان",
        themeTitle = "تھیم",
        themeLight = "روشن",
        themeDark = "گہرا",
        themeSystem = "سسٹم کے مطابق",
        widgetEmpty = "کوئی کام نہیں",
        widgetAddDescription = "نیا کام شامل کریں",
        quickAddTitle = "نیا کام شامل کریں",
        actionFailed = "کام محفوظ نہ ہو سکا۔ براہِ کرم دوبارہ کوشش کریں۔",
        confirmDeletion = "حذف کرنے کی تصدیق",
        deleteTaskConfirmation = "کیا یہ کام حذف کر دیا جائے؟ اسے واپس نہیں لایا جا سکے گا۔",
        clearCompletedConfirmation = "کیا تمام مکمل شدہ کام حذف کر دیے جائیں؟ اسے واپس نہیں لایا جا سکے گا۔"
    )

    fun of(language: AppLanguage): UiStrings = if (language == AppLanguage.URDU) urdu else english
}

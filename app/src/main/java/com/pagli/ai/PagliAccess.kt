package com.pagli.ai
// Compat shim: new PhoneTools uses PagliAccessibilityService.inst directly.
// Old code used PagliAccess.lock()/press()/readScreen()/tapText()
object PagliAccess {
    val instance get() = PagliAccessibilityService.inst
    fun lock(): Boolean = instance?.let { try { it.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN) } catch(_: Exception){ false } } ?: false
    fun press(key: String): Boolean { val a = when(key.lowercase()){ "back"->android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK; "home"->android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME; "recents"->android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_RECENTS; else->return false }; return try{ instance?.performGlobalAction(a) ?: false }catch(_:Exception){ false } }
    fun readScreen(): String = "" // use PhoneTools get_screen instead
    fun tapText(vararg texts: String): Boolean = false
}

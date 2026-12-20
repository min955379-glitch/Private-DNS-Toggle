# Private DNS Toggle release (R8) rules.
# Manifest-referenced components are kept by the default Android rules;
# these explicit keeps guard the accessibility service, widget receiver
# and update file provider against any future shrinking changes.
-keep class com.ibrahim.privatednstoggle.DnsAccessibilityService { *; }
-keep class com.ibrahim.privatednstoggle.DnsWidget { *; }
-keep class com.ibrahim.privatednstoggle.UpdateFileProvider { *; }
-keep class com.ibrahim.privatednstoggle.MainActivity { *; }
-keep class com.ibrahim.privatednstoggle.ToggleActivity { *; }

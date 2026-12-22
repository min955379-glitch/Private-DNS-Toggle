# Private DNS Toggle release (R8) rules.
# Manifest-referenced components are kept by the default Android rules;
# these explicit keeps guard every entry point against future shrinking.
-keep class com.ibrahim.privatednstoggle.DnsAccessibilityService { *; }
-keep class com.ibrahim.privatednstoggle.DnsWidget { *; }
-keep class com.ibrahim.privatednstoggle.WidgetToggleReceiver { *; }
-keep class com.ibrahim.privatednstoggle.UpdateFileProvider { *; }
-keep class com.ibrahim.privatednstoggle.UpdateInstallReceiver { *; }
-keep class com.ibrahim.privatednstoggle.UpdateJobService { *; }
-keep class com.ibrahim.privatednstoggle.PackageReplacedReceiver { *; }
-keep class com.ibrahim.privatednstoggle.MainActivity { *; }
-keep class com.ibrahim.privatednstoggle.ToggleActivity { *; }

-keep class com.ibrahim.privatednstoggle.LatencyJobService { *; }
-keep class com.ibrahim.privatednstoggle.LatencyRefreshReceiver { *; }
-keep class com.ibrahim.privatednstoggle.SmallDnsWidget { *; }

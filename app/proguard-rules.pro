# Room looks up the generated database by name and calls its empty constructor; the rules shipped with
# Room 2.6.1 keep the class but not the constructor.
-keep class * extends androidx.room.RoomDatabase { <init>(); }

# Kind, CardType, AppLang, DashboardRange and the like are stored by name: in the ledger, the sheet, the
# preferences and the saved state of a screen, which can outlive an app update.
-keep enum vn.qltc.sokysu.** { *; }

# Crash reports stay readable with the mapping file of the build.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

Semester grade management for a class: record marks, grade every subject with credits and grade points, calculate the SGPA, print or save PDF marksheets, and see class analytics. The desktop app works fully offline.

## Download

| Your computer | Download | Java needed? |
|---|---|---|
| **Windows 10 / 11** (64-bit) | **GradeFlow-{{VERSION}}-windows.zip** | No, it is included |
| **Mac with Apple chip** (M1, M2, M3, M4…) | **GradeFlow-{{VERSION}}-macos-apple-silicon.dmg** | No, it is included |
| **Mac with Intel chip** | **GradeFlow-{{VERSION}}-macos-intel.dmg** | No, it is included |
| **Linux**, or any computer with Java 17+ | **GradeFlow-{{VERSION}}.jar** | Yes, Java 17 or later (free from [adoptium.net](https://adoptium.net)) |

Not sure which Mac you have? Click the Apple menu (top-left) → **About This Mac**: **Chip: Apple M…** means Apple chip, **Processor: Intel** means Intel.

## Windows: how to run

1. Download **GradeFlow-{{VERSION}}-windows.zip**, right-click it and choose **Extract All**.
2. Open the **GradeFlow** folder and double-click **GradeFlow.exe**.
   Keep the whole folder together: `GradeFlow.exe` needs the `app` and `runtime` folders next to it.

> **First time only: "Windows protected your PC".** GradeFlow is not code-signed (that needs a paid certificate), so Windows SmartScreen shows this warning the first time. Click **More info**, then **Run anyway**. After that it opens normally.

## macOS: how to run

1. Download the **.dmg** for your Mac and double-click it.
2. Drag **GradeFlow** onto the **Applications** folder in the window that opens.
3. Open **Applications** and double-click **GradeFlow**.

> **First time only: "GradeFlow Not Opened" / "Apple could not verify…".** GradeFlow is not registered with Apple (that needs a paid Apple Developer account), so macOS blocks it the first time. To allow it:
> 1. Click **Done** on the message (not *Move to Trash*).
> 2. Open **System Settings → Privacy & Security**, scroll down to *"GradeFlow" was blocked to protect your Mac* and click **Open Anyway**.
> 3. Enter your Mac password if asked, then click **Open Anyway** again.
>
> On macOS 14 (Sonoma) or older you can instead **Control-click GradeFlow → Open → Open**.
>
> If macOS says *"GradeFlow is damaged and can't be opened"*, open **Terminal** and run
> `xattr -dr com.apple.quarantine /Applications/GradeFlow.app`, then open GradeFlow again.

## Linux (or any system with Java 17+)

Open a terminal in the download folder and run:

```
java -jar GradeFlow-{{VERSION}}.jar
```

## Your data

Everything is saved only on your own computer, and works without internet:

- Windows: `%APPDATA%\GradeFlow` (paste it into File Explorer's address bar)
- macOS: `~/Library/Application Support/GradeFlow`
- Linux: `~/.local/share/gradeflow`

Deleting the program does not delete your data.

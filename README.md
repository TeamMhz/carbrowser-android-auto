# CarBrowser — ดู YouTube และเว็บบนจอ Android Auto (เฉพาะตอนจอดรถ)

แอป Android (Kotlin) ที่ฉายเว็บเบราว์เซอร์ขึ้นจอรถผ่าน Android Auto มีหน้าเมนู (YouTube, YouTube Music,
Google, Wikipedia), ช่องพิมพ์ URL/ค้นหาด้วยคีย์บอร์ดบนจอรถ, ปุ่มย้อนกลับ/หน้าแรก/รีโหลด และแตะ/เลื่อนบนจอรถได้

> ⚠️ แอปนี้ต้องติดตั้งเอง (sideload) Google Play ไม่รับแอปแบบนี้สำหรับ Android Auto
> และวิดีโอ/เว็บจะถูก **ล็อกและหยุดเล่นอัตโนมัติเมื่อรถเคลื่อนที่** (เร็วกว่า ~5 กม./ชม.)
> จะปลดล็อกเมื่อรถหยุดนิ่ง 3 วินาที ถ้าไม่มีข้อมูลความเร็วเลย จะล็อกไว้เพื่อความปลอดภัย

## สร้างไฟล์ APK

**ทางที่ 1 — Android Studio (บนคอมพิวเตอร์)**
1. เปิด Android Studio > Open > เลือกโฟลเดอร์ `CarBrowser`
2. รอ Gradle sync เสร็จ แล้วเลือกเมนู Build > Build App Bundle(s) / APK(s) > Build APK(s)
3. ได้ไฟล์ที่ `app/build/outputs/apk/debug/app-debug.apk`

**ทางที่ 2 — บรรทัดคำสั่ง** (ต้องมี Android SDK และ JDK 17)
```
./gradlew assembleRelease
```
ได้ไฟล์ `app/build/outputs/apk/release/app-release.apk`

**ทางที่ 3 — GitHub Actions**: อัปโหลดโปรเจกต์ขึ้น GitHub แล้ว workflow `Build APK` จะสร้าง APK ให้ในแท็บ Actions

## ติดตั้งบนมือถือ
1. คัดลอก APK ไปที่มือถือแล้วเปิดติดตั้ง (อนุญาต "ติดตั้งแอปที่ไม่รู้จัก")
2. เปิดแอป CarBrowser บนมือถือ กด "อนุญาตตำแหน่ง" (ใช้ GPS ตรวจความเร็ว ถ้ารถไม่ส่งข้อมูลความเร็วมา)
3. เปิดการตั้งค่า Android Auto บนมือถือ > แตะ "Version" 10 ครั้ง > กด "OK" เพื่อเปิดโหมดนักพัฒนา
4. เมนู ⋮ > Developer settings > ติ๊ก **Unknown sources**
5. การตั้งค่า Android Auto > Customize launcher > เปิด CarBrowser
6. เชื่อมต่อรถ แล้วเปิด CarBrowser บนจอรถ

## การใช้งานบนจอรถ
- แตะบนหน้าเว็บได้ตามปกติ ลากนิ้วเพื่อเลื่อน (ถ้ารถรองรับ) หรือใช้ปุ่มลูกศรขึ้น/ลงด้านข้าง
- 🏠 หน้าแรก · ← ย้อนกลับ · 🔍 ค้นหา/URL (เปิดคีย์บอร์ดของจอรถ) · ⟳ รีโหลด
- เสียงจะออกลำโพงรถผ่าน Android Auto ตามปกติ

## ข้อจำกัดที่รู้อยู่
- ช่องกรอกข้อความ *ในหน้าเว็บ* จะไม่เปิดคีย์บอร์ดบนจอรถ ให้ใช้ปุ่ม 🔍 แทน (ค้นหา YouTube/Google ได้จากปุ่มนี้)
- จอรถบางรุ่นไม่ส่งการลากนิ้ว (scroll) มาให้แอป ให้ใช้ปุ่มลูกศรแทน
- แอปลงทะเบียนเป็น "แอปนำทาง" เพื่อให้ได้พื้นที่วาดเต็มจอ จึงอาจแสดงในหมวดนำทาง
- Android Auto อัปเดตบ่อย วิธี sideload อาจเปลี่ยนหรือถูกปิดในอนาคต
- Google กำลังทยอยเปิดให้ดู YouTube ตอนจอดแบบทางการ (Android 17 ขึ้นไป + รถที่รองรับ)

## โครงสร้างโค้ด
- `CarBrowserService.kt` จุดเริ่มที่ Android Auto เรียก
- `BrowserScreen.kt` แถบปุ่มบนจอรถ (NavigationTemplate)
- `SurfaceRenderer.kt` รับพื้นผิวจอรถ สร้าง VirtualDisplay และส่งต่อการแตะ/เลื่อน
- `BrowserPresentation.kt` WebView ที่แสดงบนจอรถ + หน้าล็อกขณะขับ
- `DrivingMonitor.kt` ตรวจความเร็วจากรถ (หรือ GPS) เพื่อล็อกหน้าจอ
- `SearchScreen.kt` คีย์บอร์ดบนจอรถสำหรับ URL/ค้นหา
- `MainActivity.kt` หน้าบนมือถือ: ขอสิทธิ์ตำแหน่ง + วิธีตั้งค่า

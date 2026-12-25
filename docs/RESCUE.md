# إنقاذ تلفزيونك: لو احتجت ترجّع كل شي مثل أول

**بالعربي أولاً. English below.**

**قبل كل شي: UrTV يصلح نفسه (من 4.4).** لو وقفت شاشتنا أو علّقت ما تبقى الشاشة سوداء:

1. نرتّبها ونفتحها لك من جديد خلال ثواني، أخف شوي، بدون ما تضغط شي. إعداداتك وتطبيقاتك مثل ما هي.
2. لو رجعت ووقفت، نفتح لك **شاشة تلفزيونك الأصلية** لحالنا، ونجرّب شاشتنا مرة ثانية بعدين لحالنا.
3. لو ما فيه شاشة أصلية، تطلع لك صفحة فيها **تطبيقاتك** تفتحها منها، ومعها زر يحدّث UrTV.

في نفس الصفحة أزرار: افتحها الحين، جرّب UrTV مرة ثانية، حدّث UrTV، إعدادات التلفزيون. 

وحالتين ثانية يساعدك فيها التلفزيون بنفسه:

- **الريموت ما يشتغل على شاشتنا؟ ما تحتاج تضغط شي:** افصل كهرباء التلفزيون وشغّله ٤ مرات ورا بعض، وكل مرة انتظر لين تطلع الشاشة. من ثاني مرة تكتب لك شاشتنا كم باقي (إلا في الوضع البسيط)، وفي المرة الرابعة تفتح الشاشة الأصلية وحدها (وبعض التلفزيونات تطلع لك صفحة قبلها ٣٠ ثانية). إعداداتك ما تتغير.
- طفيت الشاشة الأصلية من إعداد تلفزيوني، وUrTV ما يفتح؟ تطبيق إنقاذ تلفزيونك يطلع لك صفحة فيها تطبيقاتك كلها، تفتحها من هناك لين يرجع UrTV.

إذا ما نفع هذا كله، كمّل تحت.

تطمّن، تلفزيونك يرجع مثل ما كان. الشاشة الأصلية ووسيط الإعداد باقيين شغّالين (من 4.3.2). ولو لاحظت شي غريب، مثل زر الرئيسية ما يفتح شي أو التلفزيون يعيد التشغيل، فهذي الطرق من الأسهل للأطول. **ابدأ بالأولى**:

| الطريقة | تحتاج |
|---|---|
| ١. التلفزيون وحده | الريموت فقط |
| ٢. إنقاذ تلفزيونك | الريموت و Downloader (الكود 8042301) |
| ٣. جوال أندرويد | جوال أندرويد على نفس الواي فاي |
| ٤. آيفون | آيفون على نفس الواي فاي (أبطأ) |
| ٥. أي كمبيوتر فيه Chrome | كيبل USB، ويشتغل على قليل من التلفزيونات |

## ١. من التلفزيون وحده (الريموت فقط)

1. **الإعدادات ← التطبيقات ← التطبيقات الافتراضية ← الشاشة الرئيسية** (واسمه في بعض التلفزيونات تطبيق الصفحة الرئيسية) واختر الشاشة الأصلية (Google TV أو Android TV Home). بعض التلفزيونات ما فيها هذا الخيار: كمّل للخطوة ٢.
2. لو الشاشة الأصلية متوقفة: **الإعدادات ← التطبيقات ← عرض كل التطبيقات ← إظهار تطبيقات النظام**، افتح **Google TV Home** (أو **Android TV Home**) واضغط **تفعيل**. وبنفس الطريقة **وسيط الإعداد** (Setup / Android TV Setup) لو كان متوقفاً.
3. اضغط زر الرئيسية في الريموت.

## ٢. على التلفزيون: إنقاذ تلفزيونك (بلا جوال)

1. اضغط **زر الإعدادات** في الريموت ← **التطبيقات** ← **Downloader** ← **فتح**. (لو ما عندك Downloader: ثبّته من متجر Play.)
2. في Downloader اكتب **8042301** (أو الرابط كامل: `https://github.com/tshi-dev/UrTV/releases/download/apk-latest/urtv-rescue.apk`)، وثبّت **إنقاذ تلفزيونك**.
3. افتحه واضغط **رجّع التلفزيون كما كان**. لو سألك التلفزيون عن السماح بتصحيح USB، اختر **السماح دائماً**.

يشغّل كل ما أوقفه إعدادنا والشاشة الأصلية ووسيط الإعداد، ويرجّع زر الرئيسية للشاشة الأصلية، ويطفي إضافات تلفزيونك. ما يحذف شيئاً. شاشة التوقف تبقى شاشة UrTV، وتغيّرها من إعدادات التلفزيون ← شاشة التوقف. يحتاج تصحيح USB مفعّلاً (الإعدادات ← تفضيلات الجهاز ← حول ← اضغط Build سبع مرات ← خيارات المطوّر ← تصحيح USB).

## ٣. من جوال أندرويد

1. ثبّت على جوالك تطبيقاً مجانياً للـ ADB مثل **Bugjaeger** أو **Remote ADB Shell** من متجر Play.
2. الجوال والتلفزيون على نفس الواي فاي. في التلفزيون: شغّل تصحيح USB (والتصحيح عبر الشبكة إن وُجد). اعرف عنوان التلفزيون من الإعدادات ← الشبكة.
3. في التطبيق اتصل بعنوان التلفزيون (المنفذ 5555)، ووافق على رسالة التلفزيون، ثم الصق هذا السطر كما هو:

```
pm enable com.google.android.apps.tv.launcherx; pm enable com.google.android.tvlauncher; pm enable com.google.android.tungsten.setupwraith; cmd role add-role-holder --user 0 android.app.role.HOME com.google.android.apps.tv.launcherx; cmd role add-role-holder --user 0 android.app.role.HOME com.google.android.tvlauncher; input keyevent KEYCODE_HOME
```

السطر يشغّل الشاشة الأصلية (Google TV أو Android TV) ووسيط الإعداد ويرجّع لها زر الرئيسية. أي سطر لا يخص تلفزيونك يطلع خطأ ويكمل الباقي، هذا طبيعي.

## ٤. من آيفون: iSH

يحتاج: تطبيق **iSH Shell** (مجاني في App Store)، الآيفون والتلفزيون على نفس الواي فاي، وتصحيح USB مع **التصحيح عبر الشبكة** في التلفزيون (المنفذ 5555). أبطأ من الجوال الأندرويد، وخلّ iSH مفتوحاً قدامك وهو يشتغل (الآيفون يوقفه لو طلعت منه).

1. افتح iSH واكتب (يحتاج إنترنت، مرة وحدة):
   `apk update && apk add android-tools`
2. اتصل بالتلفزيون (اكتب عنوانه مكان `عنوان_التلفزيون`)، ولما تطلع رسالة التلفزيون اختر السماح دائماً:
   `adb connect عنوان_التلفزيون:5555`
3. اكتب `adb shell` واضغط إدخال، ثم الصق السطر نفسه من الطريقة ٣.

لو `adb connect` ما رد: تأكد إن التلفزيون يقبل التصحيح عبر الشبكة على 5555، أو استعمل الطريقة ٣ أو ٥.

## ٥. من أي كمبيوتر فيه Chrome (بلا تثبيت): Tango

يحتاج: Chrome أو Edge على كمبيوتر، و**كيبل USB** بين الكمبيوتر والتلفزيون، وتصحيح USB في التلفزيون. أغلب التلفزيونات منفذ USB فيها للفلاش فقط وما تقبل كمبيوتر، فهذي الطريقة تشتغل على أجهزة البث اللي منفذها يقبل كيبل بيانات (مثل بعض أجهزة Google TV وAndroid TV box). المتصفح ما يقدر يتصل بالتلفزيون عبر الواي فاي بلا برنامج إضافي.

1. افتح **tangoapp.dev** (Tango، مفتوح المصدر، رخصة MIT).
2. اضغط **Add** واختر التلفزيون، ووافق على رسالة التلفزيون.
3. افتح **Shell** والصق السطر نفسه من الطريقة ٣.

## الواي فاي محفوظ عند وسيط الإعداد (طريقة مجرّبة)

في بعض التلفزيونات (TCL وشاومي وأجهزة Google TV) شبكة البيت انحفظت وقت معالج التشغيل الأول، فهي ملك وسيط الإعداد. الإعداد يطلب منك تنساها وترجع تتصل بها من الإعدادات. لو ما ظهر خيار انسَ الشبكة أو التلفزيون ما رضي (جرّبها مستخدم على شاومي ونجحت):

1. شغّل **نقطة اتصال** من جوالك، واتصل بها من التلفزيون (الإعدادات ← الشبكة).
2. وهو على نقطة الاتصال: اختر شبكة البيت ← **انسَ الشبكة**.
3. ارجع اتصل بشبكة البيت من **الإعدادات** بنفس كلمة المرور (خلّها قدامك قبل)، وطفّ نقطة الاتصال.

لا تحذف الشبكة ولا ملفاتها بأي طريقة ثانية، ولا توقف وسيط الإعداد بنفسك.

---

## English

**First, UrTV and the TV help by themselves (since 4.4).** If our home stops or freezes, the screen does not stay black. We tidy it and open it again within seconds, a little lighter, with no press; your settings and apps stay as they are. If it stops again we open the TV's own home by ourselves and try ours later. A TV with no home of its own gets a page with your apps, a button that looks for an update, and the TV's settings. And **if the remote does nothing on our home, there is nothing to press:** unplug the TV and plug it in again, four times in a row, and wait each time until the picture is there. From the second time our home says how often more (not in the simple mode, which shows no lines); the fourth time the TV's own home opens by itself (on some TVs a page of ours stands there for 30 seconds first). No setting changes.

Your TV can also go back to how it was. Its own home and its setup wizard stay on (since 4.3.2). If something still looks odd, for example Home opens nothing or the TV keeps restarting, use one of these routes, easiest first:

1. **The TV alone (remote only).** Settings → Apps → Default apps → Home app → the stock home (Google TV / Android TV Home); not every TV has it. If the stock home was turned off: Settings → Apps → See all apps → Show system apps → Google TV Home (or Android TV Home) → Enable; the same for the setup wizard. Press Home.
2. **On the TV: إنقاذ تلفزيونك (UrTV Rescue), no phone.** Remote's Settings key → Apps → Downloader → Open; in Downloader enter **8042301** (or the whole link: `https://github.com/tshi-dev/UrTV/releases/download/apk-latest/urtv-rescue.apk`), install, open, press رجّع التلفزيون كما كان. When the TV asks about USB debugging, choose Always allow. It turns on what our setup turned off, the stock home and the setup wizard, gives Home back to the stock home and turns إضافات تلفزيونك off. Nothing is removed. The screensaver stays ours (the owner, 4.4): the rescue says so and where to change it (the TV's Settings, Screen saver). Needs USB debugging on.
3. **Android phone** (Bugjaeger or Remote ADB Shell, free on Play): same Wi-Fi, connect to the TV's address on port 5555, accept the prompt, paste the line above.
4. **iPhone: iSH Shell** (free, App Store), same Wi-Fi, network debugging on the TV (port 5555): `apk update && apk add android-tools`, `adb connect TV_ADDRESS:5555`, accept the prompt, `adb shell`, paste the same line. Slow; keep iSH in front while it runs (iOS pauses it in the background).
5. **Any computer with Chrome, nothing installed: Tango** (tangoapp.dev, open source, MIT). Needs a USB data cable to the TV: most TVs' USB ports only take a flash drive, so this works on streaming boxes whose port takes a data cable. A browser cannot reach the TV over Wi-Fi without a helper program. Add → pick the TV → accept the prompt → Shell → paste the same line.

**The Wi-Fi network belongs to the setup wizard (a tested route).** On some TVs (TCL, Xiaomi, Google TV sets) the home network was saved during the first-run wizard, so the setup asks you to forget it and join it again in Settings. If Forget network is missing or the TV refuses (a user's tested route on a Xiaomi): 1. turn on a **hotspot** on your phone and join it from the TV; 2. while on the hotspot, pick the home network → **Forget network**; 3. join the home network again from **Settings** with the same password, and turn the hotspot off. Never delete the network or its files any other way, and never turn the setup wizard off by hand.

package com.photoresizer.app

data class LangItem(val code: String, val name: String)

data class AppStrings(
    val appTitle: String,
    val gallery: String,
    val camera: String,
    val bgStudio: String,
    val uploadHint: String,
    val uploadSub: String,
    val noCrop: String,
    val freeCrop: String,
    val allSizes: String,
    val angle: String,
    val zoom: String,
    val widthHint: String,
    val heightHint: String,
    val dpiLabel: String,
    val targetKb: String,
    val saveJpg: String,
    val savePdf: String,
    val presetCustom: String,
    val presetMobile: String,
    val presetTablet: String,
    val presetDesktop: String,
    val presetPassport: String,
    val presetSignature: String,
    val infoCustom: String,
    val infoMobile: String,
    val infoTablet: String,
    val infoDesktop: String,
    val infoPassport: String,
    val infoSignature: String,
    val pickLangTitle: String,
    val pickPhotoFirst: String,
    val processing: String,
    val removingBg: String
)

object AppLangs {
    val secondaryList = listOf(
        LangItem("hi", "हिन्दी (Hindi)"),
        LangItem("bn", "বাংলা (Bengali)"),
        LangItem("mr", "मराठी (Marathi)"),
        LangItem("te", "తెలుగు (Telugu)"),
        LangItem("ta", "தமிழ் (Tamil)"),
        LangItem("gu", "ગુજરાતી (Gujarati)"),
        LangItem("kn", "ಕನ್ನಡ (Kannada)"),
        LangItem("ml", "മലയാളം (Malayalam)"),
        LangItem("pa", "ਪੰਜਾਬੀ (Punjabi)"),
        LangItem("or", "ଓଡ଼ିଆ (Odia)"),
        LangItem("ur", "اردو (Urdu)"),
        LangItem("es", "Español (Spanish)"),
        LangItem("ar", "العربية (Arabic)"),
        LangItem("fr", "Français (French)")
    )

    private val en = AppStrings(
        appTitle = "Photo Resizer",
        gallery = "Gallery",
        camera = "Camera",
        bgStudio = "BG Remove",
        uploadHint = "Upload Photo or Capture from Camera",
        uploadSub = "No-Crop Zoom, 8-Side Crop, All Sizes, DPI, KB & BG Studio",
        noCrop = "No Crop",
        freeCrop = "Free Crop",
        allSizes = "All Sizes",
        angle = "Rotate",
        zoom = "Zoom",
        widthHint = "Width (px)",
        heightHint = "Height (px)",
        dpiLabel = "DPI",
        targetKb = "Target KB",
        saveJpg = "Save JPG",
        savePdf = "Save PDF",
        presetCustom = "Custom",
        presetMobile = "Mobile",
        presetTablet = "Tablet",
        presetDesktop = "Window/PC",
        presetPassport = "Passport",
        presetSignature = "Sign",
        infoCustom = "Custom Size: Enter any Width × Height in pixels.",
        infoMobile = "Mobile Screen (1080×1920 px): Fits full vertical Phone/Mobile screen (9:16).",
        infoTablet = "Tablet Screen (1536×2048 px): Fits medium/large Tablet & iPad screen (3:4).",
        infoDesktop = "Desktop / Window Screen (1920×1080 px): Fits Computer / Laptop Window screen (16:9).",
        infoPassport = "Passport Size (413×531 px @ 300 DPI): Standard 3.5×4.5 cm govt form photo.",
        infoSignature = "Signature Size (300×100 px): Best for online exam form signature.",
        pickLangTitle = "Choose 2nd Language (English + Local)",
        pickPhotoFirst = "Please upload or capture a photo first",
        processing = "Resizing & optimizing photo...",
        removingBg = "Removing background (1st time needs internet)..."
    )

    private val hi = AppStrings(
        appTitle = "फोटो रिसाइज़र",
        gallery = "गैलरी",
        camera = "कैमरा",
        bgStudio = "बैकग्राउंड",
        uploadHint = "फोटो अपलोड करें या कैमरे से खींचें",
        uploadSub = "बिना क्रॉप ज़ूम, 8-साइड क्रॉप, सभी साइज़, DPI, KB और BG",
        noCrop = "बिना क्रॉप",
        freeCrop = "फ्री क्रॉप",
        allSizes = "सभी साइज़",
        angle = "घुमाएं",
        zoom = "ज़ूम",
        widthHint = "चौड़ाई (px)",
        heightHint = "लंबाई (px)",
        dpiLabel = "DPI",
        targetKb = "साइज़ (KB)",
        saveJpg = "JPG सेव",
        savePdf = "PDF सेव",
        presetCustom = "कस्टम",
        presetMobile = "मोबाइल",
        presetTablet = "टैबलेट",
        presetDesktop = "विंडो/PC",
        presetPassport = "पासपोर्ट",
        presetSignature = "हस्ताक्षर",
        infoCustom = "कस्टम साइज़: अपनी मर्ज़ी की चौड़ाई × लंबाई लिखें।",
        infoMobile = "मोबाइल स्क्रीन (1080×1920 px): यह मोबाइल फोन की पूरी स्क्रीन (9:16) के हिसाब से है।",
        infoTablet = "टैबलेट स्क्रीन (1536×2048 px): यह टैबलेट और बड़े पैड स्क्रीन (3:4) के हिसाब से है।",
        infoDesktop = "डेस्कटॉप / विंडो स्क्रीन (1920×1080 px): यह कंप्यूटर और लैपटॉप विंडो (16:9) के हिसाब से होता है।",
        infoPassport = "पासपोर्ट फोटो (413×531 px @ 300 DPI): सरकारी फॉर्म और पासपोर्ट के लिए।",
        infoSignature = "हस्ताक्षर साइज़ (300×100 px): ऑनलाइन फॉर्म में सिग्नेचर के लिए।",
        pickLangTitle = "अपनी दूसरी भाषा चुनें (English + आपकी भाषा)",
        pickPhotoFirst = "कृपया पहले गैलरी या कैमरे से फोटो चुनें",
        processing = "फोटो रिसाइज़ हो रही है...",
        removingBg = "बैकग्राउंड हट रहा है (पहली बार इंटरनेट ज़रूरी)..."
    )

    private val bn = en.copy(
        appTitle = "ফটো রিসাইজার", gallery = "গ্যালারি", camera = "ক্যামেরা", bgStudio = "ব্যাকগ্রাউন্ড",
        noCrop = "নো ক্রপ", freeCrop = "ফ্রি ক্রপ", allSizes = "সব সাইজ", angle = "ঘোরান", zoom = "জুম",
        saveJpg = "JPG সেভ", savePdf = "PDF সেভ", presetMobile = "মোবাইল", presetTablet = "ট্যাবলেট",
        presetDesktop = "উইন্ডো/PC", infoMobile = "মোবাইল স্ক্রিন (1080×1920): মোবাইল স্ক্রিন অনুযায়ী।",
        infoTablet = "ট্যাবলেট স্ক্রিন (1536×2048): ট্যাবলেট স্ক্রিন অনুযায়ী।",
        infoDesktop = "ডেস্কটপ / উইন্ডো (1920×1080): কম্পিউটার উইন্ডো স্ক্রিন অনুযায়ী।"
    )

    private val mr = en.copy(
        appTitle = "फोटो रिसाइझर", gallery = "गॅलरी", camera = "कॅमेरा", bgStudio = "बॅकग्राउंड",
        noCrop = "नो क्रॉप", freeCrop = "फ्री क्रॉप", allSizes = "सर्व साईझ", angle = "फिरवा", zoom = "झूम",
        saveJpg = "JPG सेव्ह", savePdf = "PDF सेव्ह", presetMobile = "मोबाईल", presetTablet = "टॅबलेट",
        presetDesktop = "विंडो/PC", infoMobile = "मोबाईल स्क्रीन (1080×1920): मोबाईल स्क्रीननुसार.",
        infoTablet = "टॅबलेट स्क्रीन (1536×2048): टॅबलेट स्क्रीननुसार.",
        infoDesktop = "डेस्कटॉप / विंडो (1920×1080): संगणक विंडो स्क्रीननुसार."
    )

    private val te = en.copy(
        appTitle = "ఫోటో రీసైజర్", gallery = "గ్యాలరీ", camera = "కెమెరా", bgStudio = "బ్యాక్‌గ్రౌండ్",
        noCrop = "క్రాప్ వద్దు", freeCrop = "ఫ్రీ క్రాప్", allSizes = "అన్ని సైజులు", angle = "తిప్పండి", zoom = "జూమ్",
        saveJpg = "JPG సేవ్", savePdf = "PDF సేవ్", presetMobile = "మొబైల్", presetTablet = "టాబ్లెట్",
        presetDesktop = "విండో/PC", infoMobile = "మొబైల్ స్క్రీన్ (1080×1920): ఫోన్ స్క్రీన్ ప్రకారం.",
        infoTablet = "టాబ్లెట్ స్క్రీన్ (1536×2048): టాబ్లెట్ స్క్రీన్ ప్రకారం.",
        infoDesktop = "డెస్క్‌టాప్ / విండో (1920×1080): కంప్యూటర్ విండో స్క్రీన్ ప్రకారం."
    )

    private val ta = en.copy(
        appTitle = "போட்டோ ரீசைசர்", gallery = "கேலரி", camera = "கேமரா", bgStudio = "பின்னணி",
        noCrop = "கிராப் இல்லை", freeCrop = "ஃப்ரீ கிராப்", allSizes = "அனைத்து அளவு", angle = "சுழற்று", zoom = "ஜூம்",
        saveJpg = "JPG சேமி", savePdf = "PDF சேமி", presetMobile = "மொபைல்", presetTablet = "டேப்லெட்",
        presetDesktop = "விண்டோ/PC", infoMobile = "மொபைல் திரை (1080×1920): மொபைல் திரைக்கு ஏற்றது.",
        infoTablet = "டேப்லெட் திரை (1536×2048): டேப்லெட் திரைக்கு ஏற்றது.",
        infoDesktop = "டெஸ்க்டாப் / விண்டோ (1920×1080): கணினி விண்டோ திரைக்கு ஏற்றது."
    )

    private val gu = en.copy(
        appTitle = "ફોટો રીસાઈઝર", gallery = "ગેલેરી", camera = "કેમેરા", bgStudio = "બેકગ્રાઉન્ડ",
        noCrop = "ક્રોપ નહીં", freeCrop = "ફ્રી ક્રોપ", allSizes = "બધા સાઈઝ", angle = "ફેરવો", zoom = "ઝૂમ",
        saveJpg = "JPG સેવ", savePdf = "PDF સેવ", presetMobile = "મોબાઈલ", presetTablet = "ટેબલેટ",
        presetDesktop = "વિન્ડો/PC", infoMobile = "મોબાઈલ સ્ક્રીન (1080×1920): મોબાઈલ સ્ક્રીન મુજબ.",
        infoTablet = "ટેબલેટ સ્ક્રીન (1536×2048): ટેબલેટ સ્ક્રીન મુજબ.",
        infoDesktop = "ડેસ્કટોપ / વિન્ડો (1920×1080): કોમ્પ્યુટર વિન્ડો સ્ક્રીન મુજબ."
    )

    private val kn = en.copy(
        appTitle = "ಫೋಟೋ ರೀಸೈಜರ್", gallery = "ಗ್ಯಾಲರಿ", camera = "ಕ್ಯಾಮೆರಾ", bgStudio = "ಹಿನ್ನೆಲೆ",
        noCrop = "ಕ್ರಾಪ್ ಬೇಡ", freeCrop = "ಫ್ರೀ ಕ್ರಾಪ್", allSizes = "ಎಲ್ಲಾ ಅಳತೆ", angle = "ತಿರುಗಿಸಿ", zoom = "ಜೂಮ್",
        saveJpg = "JPG ಉಳಿಸಿ", savePdf = "PDF ಉಳಿಸಿ", presetMobile = "ಮೊಬೈಲ್", presetTablet = "ಟ್ಯಾಬ್ಲೆಟ್",
        presetDesktop = "ವಿಂಡೋ/PC"
    )

    private val ml = en.copy(
        appTitle = "ഫോട്ടോ റീസൈസർ", gallery = "ഗാലറി", camera = "ക്യാമറ", bgStudio = "പശ്ചാത്തലം",
        noCrop = "ക്രോപ്പ് വേണ്ട", freeCrop = "ഫ്രീ ക്രോപ്പ്", allSizes = "എല്ലാ സൈസ്", angle = "തിരിക്കുക", zoom = "സൂം",
        saveJpg = "JPG സേവ്", savePdf = "PDF സേവ്", presetMobile = "മൊബൈൽ", presetTablet = "ടാബ്‌ലെറ്റ്",
        presetDesktop = "വിൻഡോ/PC"
    )

    private val pa = en.copy(
        appTitle = "ਫੋਟੋ ਰੀਸਾਈਜ਼ਰ", gallery = "ਗੈਲਰੀ", camera = "ਕੈਮਰਾ", bgStudio = "ਬੈਕਗ੍ਰਾਊਂਡ",
        noCrop = "ਬਿਨਾਂ ਕ੍ਰੌਪ", freeCrop = "ਫ੍ਰੀ ਕ੍ਰੌਪ", allSizes = "ਸਾਰੇ ਸਾਈਜ਼", angle = "ਘੁਮਾਓ", zoom = "ਜ਼ੂਮ",
        saveJpg = "JPG ਸੇਵ", savePdf = "PDF ਸੇਵ", presetMobile = "ਮੋਬਾਈਲ", presetTablet = "ਟੈਬਲੇਟ",
        presetDesktop = "ਵਿੰਡੋ/PC"
    )

    private val or = en.copy(
        appTitle = "ଫଟୋ ରିସାଇଜର୍", gallery = "ଗ୍ୟାଲେରୀ", camera = "କ୍ୟାମେରା", bgStudio = "ବ୍ୟାକଗ୍ରାଉଣ୍ଡ",
        noCrop = "ନୋ କ୍ରପ୍", freeCrop = "ଫ୍ରି କ୍ରପ୍", allSizes = "ସବୁ ସାଇଜ୍", angle = "ଘୂରାନ୍ତୁ", zoom = "ଜୁମ୍",
        saveJpg = "JPG ସେଭ୍", savePdf = "PDF ସେଭ୍", presetMobile = "ମୋବାଇଲ୍", presetTablet = "ଟ୍ୟାବଲେଟ୍",
        presetDesktop = "ୱିଣ୍ଡୋ/PC"
    )

    private val ur = en.copy(
        appTitle = "فوٹو ری سائزر", gallery = "گیلری", camera = "کیمرہ", bgStudio = "بیک گراؤنڈ",
        noCrop = "بغیر کراپ", freeCrop = "فری کراپ", allSizes = "تمام سائز", angle = "گھمائیں", zoom = "زوم",
        saveJpg = "JPG محفوظ", savePdf = "PDF محفوظ", presetMobile = "موبائل", presetTablet = "ٹیبلیٹ",
        presetDesktop = "ونڈو/PC"
    )

    private val es = en.copy(
        appTitle = "Editor de Fotos", gallery = "Galería", camera = "Cámara", bgStudio = "Fondo IA",
        noCrop = "Sin Recorte", freeCrop = "Libre", allSizes = "Tamaños", angle = "Rotar", zoom = "Zoom",
        saveJpg = "Guardar JPG", savePdf = "Guardar PDF", presetMobile = "Móvil", presetTablet = "Tableta",
        presetDesktop = "PC/Ventana", infoMobile = "Pantalla Móvil (1080×1920 px): Formato vertical 9:16.",
        infoTablet = "Pantalla Tableta (1536×2048 px): Formato 3:4.",
        infoDesktop = "Pantalla PC / Ventana (1920×1080 px): Formato panorámico 16:9."
    )

    private val ar = en.copy(
        appTitle = "مغير حجم الصور", gallery = "المعرض", camera = "الكاميرا", bgStudio = "إزالة الخلفية",
        noCrop = "بدون قص", freeCrop = "قص حر", allSizes = "كل المقاسات", angle = "تدوير", zoom = "تكبير",
        saveJpg = "حفظ JPG", savePdf = "حفظ PDF", presetMobile = "جوال", presetTablet = "تابلت",
        presetDesktop = "كمبيوتر"
    )

    private val fr = en.copy(
        appTitle = "Redimensionneur", gallery = "Galerie", camera = "Caméra", bgStudio = "Fond IA",
        noCrop = "Sans Rogner", freeCrop = "Libre", allSizes = "Tailles", angle = "Pivoter", zoom = "Zoom",
        saveJpg = "Enreg. JPG", savePdf = "Enreg. PDF", presetMobile = "Mobile", presetTablet = "Tablette",
        presetDesktop = "PC/Fenêtre"
    )

    fun get(code: String): AppStrings = when (code) {
        "hi" -> hi
        "bn" -> bn
        "mr" -> mr
        "te" -> te
        "ta" -> ta
        "gu" -> gu
        "kn" -> kn
        "ml" -> ml
        "pa" -> pa
        "or" -> or
        "ur" -> ur
        "es" -> es
        "ar" -> ar
        "fr" -> fr
        else -> en
    }
}

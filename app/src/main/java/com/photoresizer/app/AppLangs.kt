package com.photoresizer.app

data class LangItem(val code: String, val name: String)

data class AppStrings(
    val appTitle: String,
    val gallery: String,
    val camera: String,
    val bgRemove: String,
    val photoUpload: String,
    val chooseLang: String,
    val free: String,
    val width: String,
    val height: String,
    val dpi: String,
    val kb: String,
    val apply: String,
    val cancel: String,
    val saveJpg: String,
    val savePdf: String,
    val galleryBg: String,
    val pickPhotoFirst: String,
    val processing: String,
    val removingBg: String
)

object AppLangs {
    val all = listOf(
        LangItem("en", "English"),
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
        LangItem("as", "অসমীয়া (Assamese)"),
        LangItem("ne", "नेपाली (Nepali)"),
        LangItem("sa", "संस्कृतम् (Sanskrit)"),
        LangItem("es", "Español (Spanish)"),
        LangItem("fr", "Français (French)"),
        LangItem("de", "Deutsch (German)"),
        LangItem("it", "Italiano (Italian)"),
        LangItem("pt", "Português (Portuguese)"),
        LangItem("ru", "Русский (Russian)"),
        LangItem("ar", "العربية (Arabic)"),
        LangItem("zh", "中文 (Chinese)"),
        LangItem("ja", "日本語 (Japanese)"),
        LangItem("ko", "한국어 (Korean)"),
        LangItem("id", "Bahasa Indonesia"),
        LangItem("ms", "Bahasa Melayu"),
        LangItem("tr", "Türkçe (Turkish)"),
        LangItem("vi", "Tiếng Việt"),
        LangItem("th", "ไทย (Thai)"),
        LangItem("fa", "فارسی (Persian)"),
        LangItem("pl", "Polski (Polish)"),
        LangItem("uk", "Українська (Ukrainian)"),
        LangItem("nl", "Nederlands (Dutch)"),
        LangItem("sw", "Kiswahili (Swahili)"),
        LangItem("fil", "Filipino (Tagalog)")
    )

    private val en = AppStrings(
        appTitle = "Photo Resizer", gallery = "Gallery", camera = "Camera", bgRemove = "Background Remove",
        photoUpload = "Photo Upload", chooseLang = "Choose Language", free = "Free",
        width = "Width", height = "Height", dpi = "DPI", kb = "Target KB",
        apply = "Apply", cancel = "Cancel", saveJpg = "Save JPG", savePdf = "Save PDF",
        galleryBg = "Gallery Background", pickPhotoFirst = "Please upload photo first",
        processing = "Processing...", removingBg = "Removing background..."
    )

    private val map = mapOf(
        "en" to en,
        "hi" to AppStrings("फोटो रिसाइज़र", "गैलरी", "कैमरा", "बैकग्राउंड रिमूव", "फोटो अपलोड", "भाषा चुनें", "फ्री", "चौड़ाई", "लंबाई", "डीपीआई", "साइज़ KB", "लागू करें", "रद्द करें", "JPG सेव", "PDF सेव", "गैलरी बैकग्राउंड", "पहले फोटो चुनें", "प्रोसेस हो रहा है...", "बैकग्राउंड हट रहा है..."),
        "bn" to AppStrings("ফটো রিসাইজার", "গ্যালারি", "ক্যামেরা", "ব্যাকগ্রাউন্ড রিমুভ", "ফটো আপলোড", "ভাষা নির্বাচন করুন", "ফ্রি", "প্রস্থ", "উচ্চতা", "DPI", "সাইজ KB", "প্রয়োগ", "বাতিল", "JPG সেভ", "PDF সেভ", "গ্যালারি ব্যাকগ্রাউন্ড", "আগে ছবি নির্বাচন করুন", "প্রসেসিং...", "ব্যাকগ্রাউন্ড সরানো হচ্ছে..."),
        "mr" to AppStrings("फोटो रिसाइझर", "गॅलरी", "कॅमेरा", "बॅकग्राउंड रिमूव्ह", "फोटो अपलोड", "भाषा निवडा", "फ्री", "रुंदी", "उंची", "डीपीआई", "साईझ KB", "लागू करा", "रद्द करा", "JPG सेव्ह", "PDF सेव्ह", "गॅलरी बॅकग्राउंड", "आधी फोटो निवडा", "प्रक्रिया सुरू...", "बॅकग्राउंड हटवत आहे..."),
        "te" to AppStrings("ఫోటో రీసైజర్", "గ్యాలరీ", "కెమెరా", "బ్యాక్‌గ్రౌండ్ తొలగించు", "ఫోటో అప్‌లోడ్", "భాష ఎంచుకోండి", "ఫ్రీ", "వెడల్పు", "ఎత్తు", "DPI", "సైజ్ KB", "వర్తించు", "రద్దు", "JPG సేవ్", "PDF సేవ్", "గ్యాలరీ బ్యాక్‌గ్రౌండ్", "ముందు ఫోటో ఎంచుకోండి", "ప్రాసెసింగ్...", "బ్యాక్‌గ్రౌండ్ తొలగిస్తోంది..."),
        "ta" to AppStrings("போட்டோ ரீசைசர்", "கேலரி", "கேமரா", "பின்னணி நீக்கு", "புகைப்படம் பதிவேற்று", "மொழி தேர்வு", "ஃப்ரீ", "அகலம்", "உயரம்", "DPI", "அளவு KB", "பயன்படுத்து", "ரத்து", "JPG சேமி", "PDF சேமி", "கேலரி பின்னணி", "முதலில் படம் தேர்ந்தெடுக்கவும்", "செயலாக்குகிறது...", "பின்னணி நீக்குகிறது..."),
        "gu" to AppStrings("ફોટો રીસાઈઝર", "ગેલેરી", "કેમેરા", "બેકગ્રાઉન્ડ રિમૂવ", "ફોટો અપલોડ", "ભાષા પસંદ કરો", "ફ્રી", "પહોળાઈ", "ઊંચાઈ", "DPI", "સાઈઝ KB", "લાગુ કરો", "રદ કરો", "JPG સેવ", "PDF સેવ", "ગેલેરી બેકગ્રાઉન્ડ", "પહેલા ફોટો પસંદ કરો", "પ્રોસેસિંગ...", "બેકગ્રાઉન્ડ દૂર થાય છે..."),
        "kn" to AppStrings("ಫೋಟೋ ರೀಸೈಜರ್", "ಗ್ಯಾಲರಿ", "ಕ್ಯಾಮೆರಾ", "ಹಿನ್ನೆಲೆ ತೆಗೆ", "ಫೋಟೋ ಅಪ್‌ಲೋಡ್", "ಭಾಷೆ ಆಯ್ಕೆ", "ಫ್ರೀ", "ಅಗಲ", "ಎತ್ತರ", "DPI", "ಗಾತ್ರ KB", "ಅನ್ವಯಿಸು", "ರದ್ದು", "JPG ಉಳಿಸಿ", "PDF ಉಳಿಸಿ", "ಗ್ಯಾಲರಿ ಹಿನ್ನೆಲೆ", "ಮೊದಲು ಫೋಟೋ ಆಯ್ಕೆಮಾಡಿ", "ಪ್ರಕ್ರಿಯೆ...", "ಹಿನ್ನೆಲೆ ತೆಗೆಯುತ್ತಿದೆ..."),
        "ml" to AppStrings("ഫോട്ടോ റീസൈസർ", "ഗാലറി", "ക്യാമറ", "പശ്ചാത്തലം നീക്കുക", "ഫോട്ടോ അപ്‌ലോഡ്", "ഭാഷ തിരഞ്ഞെടുക്കുക", "ഫ്രീ", "വീതി", "ഉയരം", "DPI", "സൈസ് KB", "പ്രയോഗിക്കുക", "റദ്ദാക്കുക", "JPG സേവ്", "PDF സേവ്", "ഗാലറി പശ്ചാത്തലം", "ആദ്യം ഫോട്ടോ തിരഞ്ഞെടുക്കുക", "പ്രോസസ്സിംഗ്...", "പശ്ചാത്തലം നീക്കുന്നു..."),
        "pa" to AppStrings("ਫੋਟੋ ਰੀਸਾਈਜ਼ਰ", "ਗੈਲਰੀ", "ਕੈਮਰਾ", "ਬੈਕਗ੍ਰਾਊਂਡ ਹਟਾਓ", "ਫੋਟੋ ਅੱਪਲੋਡ", "ਭਾਸ਼ਾ ਚੁਣੋ", "ਫ੍ਰੀ", "ਚੌੜਾਈ", "ਉਚਾਈ", "DPI", "ਸਾਈਜ਼ KB", "ਲਾਗੂ ਕਰੋ", "ਰੱਦ ਕਰੋ", "JPG ਸੇਵ", "PDF ਸੇਵ", "ਗੈਲਰੀ ਬੈਕਗ੍ਰਾਊਂਡ", "ਪਹਿਲਾਂ ਫੋਟੋ ਚੁਣੋ", "ਪ੍ਰੋਸੈਸ ਹੋ ਰਿਹਾ ਹੈ...", "ਬੈਕਗ੍ਰਾਊਂਡ ਹਟ ਰਿਹਾ ਹੈ..."),
        "or" to AppStrings("ଫଟୋ ରିସାଇଜର୍", "ଗ୍ୟାଲେରୀ", "କ୍ୟାମେରା", "ବ୍ୟାକଗ୍ରାଉଣ୍ଡ ହଟାନ୍ତୁ", "ଫଟୋ ଅପଲୋଡ୍", "ଭାଷା ବାଛନ୍ତୁ", "ଫ୍ରି", "ପ୍ରସ୍ଥ", "ଉଚ୍ଚତା", "DPI", "ସାଇଜ୍ KB", "ଲାଗୁ କରନ୍ତୁ", "ବାତିଲ୍", "JPG ସେଭ୍", "PDF ସେଭ୍", "ଗ୍ୟାଲେରୀ ବ୍ୟାକଗ୍ରାଉଣ୍ଡ", "ପ୍ରଥମେ ଫଟୋ ବାଛନ୍ତୁ", "ପ୍ରୋସେସିଂ...", "ବ୍ୟାକଗ୍ରାଉଣ୍ଡ ହଟୁଛି..."),
        "ur" to AppStrings("فوٹو ری سائزر", "گیلری", "کیمرہ", "بیک گراؤنڈ ہٹائیں", "فوٹو اپ لوڈ", "زبان منتخب کریں", "فری", "چوڑائی", "اونچائی", "DPI", "سائز KB", "لاگو کریں", "منسوخ", "JPG محفوظ", "PDF محفوظ", "گیلری بیک گراؤنڈ", "پہلے تصویر منتخب کریں", "پراسیسنگ...", "بیک گراؤنڈ ہٹایا جا رہا ہے..."),
        "as" to AppStrings("ফটো ৰিছাইজাৰ", "গেলেৰী", "কেমেৰা", "বেকগ্ৰাউণ্ড আঁতৰাওক", "ফটো আপলোড", "ভাষা বাছক", "ফ্ৰী", "প্ৰস্থ", "উচ্চতা", "DPI", "চাইজ KB", "প্ৰয়োগ", "বাতিল", "JPG চেভ", "PDF চেভ", "গেলেৰী বেকগ্ৰাউণ্ড", "প্ৰথমে ফটো বাছক", "প্ৰচেছিং...", "বেকগ্ৰাউণ্ড আঁতৰিছে..."),
        "ne" to AppStrings("फोटो रिसाइजर", "ग्यालेरी", "क्यामेरा", "ब्याकग्राउन्ड हटाउनुहोस्", "फोटो अपलोड", "भाषा छान्नुहोस्", "फ्री", "चौडाइ", "उचाइ", "DPI", "साइज KB", "लागू गर्नुहोस्", "रद्द", "JPG सेभ", "PDF सेभ", "ग्यालेरी ब्याकग्राउन्ड", "पहिले फोटो छान्नुहोस्", "प्रोसेस हुँदै...", "ब्याकग्राउन्ड हट्दै..."),
        "sa" to AppStrings("चित्रपरिमितिः", "चित्रसंग्रहः", "चित्रयन्त्रम्", "पृष्ठभूमिं हरतु", "चित्रं अपलोड्", "भाषां चिनोतु", "मुक्तम्", "विस्तारः", "उच्चता", "DPI", "परिमाणं KB", "प्रयोजयतु", "निरस्यतु", "JPG रक्षतु", "PDF रक्षतु", "संग्रहपृष्ठभूमिः", "प्रथमं चित्रं चिनोतु", "प्रक्रिया...", "पृष्ठभूमिः ह्रियते..."),
        "es" to AppStrings("Editor de Fotos", "Galería", "Cámara", "Quitar Fondo", "Subir Foto", "Elegir Idioma", "Libre", "Ancho", "Alto", "DPI", "Tamaño KB", "Aplicar", "Cancelar", "Guardar JPG", "Guardar PDF", "Fondo Galería", "Elige una foto primero", "Procesando...", "Quitando fondo..."),
        "fr" to AppStrings("Redimensionneur", "Galerie", "Caméra", "Supprimer Fond", "Importer Photo", "Choisir Langue", "Libre", "Largeur", "Hauteur", "DPI", "Taille KB", "Appliquer", "Annuler", "Enreg. JPG", "Enreg. PDF", "Fond Galerie", "Choisissez une photo", "Traitement...", "Suppression du fond..."),
        "de" to AppStrings("Foto-Größenänderer", "Galerie", "Kamera", "Hintergrund entf.", "Foto hochladen", "Sprache wählen", "Frei", "Breite", "Höhe", "DPI", "Ziel KB", "Anwenden", "Abbrechen", "JPG speichern", "PDF speichern", "Galerie-Hintergrund", "Bitte Foto wählen", "Verarbeitung...", "Hintergrund wird entfernt..."),
        "it" to AppStrings("Ridimensiona Foto", "Galleria", "Fotocamera", "Rimuovi Sfondo", "Carica Foto", "Scegli Lingua", "Libero", "Larghezza", "Altezza", "DPI", "Dim. KB", "Applica", "Annulla", "Salva JPG", "Salva PDF", "Sfondo Galleria", "Scegli prima una foto", "Elaborazione...", "Rimozione sfondo..."),
        "pt" to AppStrings("Redimensionar Foto", "Galeria", "Câmera", "Remover Fundo", "Enviar Foto", "Escolher Idioma", "Livre", "Largura", "Altura", "DPI", "Alvo KB", "Aplicar", "Cancelar", "Salvar JPG", "Salvar PDF", "Fundo Galeria", "Escolha uma foto", "Processando...", "Removendo fundo..."),
        "ru" to AppStrings("Редактор Фото", "Галерея", "Камера", "Удалить фон", "Загрузить фото", "Выбрать язык", "Своб.", "Ширина", "Высота", "DPI", "Размер KB", "Применить", "Отмена", "Сохр. JPG", "Сохр. PDF", "Фон из галереи", "Сначала выберите фото", "Обработка...", "Удаление фона..."),
        "ar" to AppStrings("مغير حجم الصور", "المعرض", "الكاميرا", "إزالة الخلفية", "رفع صورة", "اختر اللغة", "حر", "العرض", "الارتفاع", "DPI", "الحجم KB", "تطبيق", "إلغاء", "حفظ JPG", "حفظ PDF", "خلفية من المعرض", "اختر صورة أولاً", "جارٍ المعالجة...", "إزالة الخلفية..."),
        "zh" to AppStrings("照片缩放器", "相册", "相机", "去除背景", "上传照片", "选择语言", "自由", "宽度", "高度", "DPI", "大小 KB", "应用", "取消", "保存 JPG", "保存 PDF", "相册背景", "请先选择照片", "处理中...", "正在去背景..."),
        "ja" to AppStrings("写真リサイズ", "ギャラリー", "カメラ", "背景削除", "写真をアップ", "言語を選択", "フリー", "幅", "高さ", "DPI", "サイズ KB", "適用", "キャンセル", "JPG保存", "PDF保存", "背景画像", "先に写真を選択", "処理中...", "背景を削除中..."),
        "ko" to AppStrings("사진 크기 조절", "갤러리", "카메라", "배경 제거", "사진 업로드", "언어 선택", "자유", "너비", "높이", "DPI", "크기 KB", "적용", "취소", "JPG 저장", "PDF 저장", "갤러리 배경", "먼저 사진을 선택하세요", "처리 중...", "배경 제거 중..."),
        "id" to AppStrings("Pengubah Ukuran Foto", "Galeri", "Kamera", "Hapus Latar", "Unggah Foto", "Pilih Bahasa", "Bebas", "Lebar", "Tinggi", "DPI", "Target KB", "Terapkan", "Batal", "Simpan JPG", "Simpan PDF", "Latar Galeri", "Pilih foto dulu", "Memproses...", "Menghapus latar..."),
        "ms" to AppStrings("Pengubah Saiz Foto", "Galeri", "Kamera", "Buang Latar", "Muat Naik Foto", "Pilih Bahasa", "Bebas", "Lebar", "Tinggi", "DPI", "Saiz KB", "Guna", "Batal", "Simpan JPG", "Simpan PDF", "Latar Galeri", "Pilih foto dahulu", "Memproses...", "Membuang latar..."),
        "tr" to AppStrings("Fotoğraf Boyutlandır", "Galeri", "Kamera", "Arka Plan Sil", "Fotoğraf Yükle", "Dil Seç", "Serbest", "Genişlik", "Yükseklik", "DPI", "Hedef KB", "Uygula", "İptal", "JPG Kaydet", "PDF Kaydet", "Galeri Arka Plan", "Önce fotoğraf seçin", "İşleniyor...", "Arka plan siliniyor..."),
        "vi" to AppStrings("Đổi Cỡ Ảnh", "Thư viện", "Máy ảnh", "Xóa Nền", "Tải Ảnh Lên", "Chọn Ngôn Ngữ", "Tự do", "Rộng", "Cao", "DPI", "Cỡ KB", "Áp dụng", "Hủy", "Lưu JPG", "Lưu PDF", "Nền Thư Viện", "Chọn ảnh trước", "Đang xử lý...", "Đang xóa nền..."),
        "th" to AppStrings("ปรับขนาดรูปภาพ", "แกลเลอรี", "กล้อง", "ลบพื้นหลัง", "อัปโหลดรูป", "เลือกภาษา", "อิสระ", "กว้าง", "สูง", "DPI", "ขนาด KB", "ใช้งาน", "ยกเลิก", "บันทึก JPG", "บันทึก PDF", "พื้นหลังแกลเลอรี", "เลือกรูปก่อน", "กำลังประมวลผล...", "กำลังลบพื้นหลัง..."),
        "fa" to AppStrings("تغییر اندازه عکس", "گالری", "دوربین", "حذف پس‌زمینه", "آپلود عکس", "انتخاب زبان", "آزاد", "عرض", "ارتفاع", "DPI", "حجم KB", "اعمال", "لغو", "ذخیره JPG", "ذخیره PDF", "پس‌زمینه گالری", "ابتدا عکس انتخاب کنید", "در حال پردازش...", "در حال حذف پس‌زمینه..."),
        "pl" to AppStrings("Zmiana Rozmiaru", "Galeria", "Aparat", "Usuń Tło", "Prześlij Zdjęcie", "Wybierz Język", "Dowolny", "Szer.", "Wys.", "DPI", "Rozm. KB", "Zastosuj", "Anuluj", "Zapisz JPG", "Zapisz PDF", "Tło z Galerii", "Najpierw wybierz zdjęcie", "Przetwarzanie...", "Usuwanie tła..."),
        "uk" to AppStrings("Редактор Фото", "Галерея", "Камера", "Видалити фон", "Завантажити фото", "Вибрати мову", "Вільн.", "Ширина", "Висота", "DPI", "Розмір KB", "Застосувати", "Скасувати", "Збер. JPG", "Збер. PDF", "Фон з галереї", "Спочатку виберіть фото", "Обробка...", "Видалення фону..."),
        "nl" to AppStrings("Foto Verkleiner", "Galerij", "Camera", "Achtergrond weg", "Foto Uploaden", "Kies Taal", "Vrij", "Breedte", "Hoogte", "DPI", "Doel KB", "Toepassen", "Annuleren", "JPG Opslaan", "PDF Opslaan", "Galerij Achtergrond", "Kies eerst een foto", "Verwerken...", "Achtergrond verwijderen..."),
        "sw" to AppStrings("Kibadili Picha", "Galari", "Kamera", "Ondoa Mandhari", "Pakia Picha", "Chagua Lugha", "Huru", "Upana", "Urefu", "DPI", "Ukubwa KB", "Tumia", "Ghairi", "Hifadhi JPG", "Hifadhi PDF", "Mandhari ya Galari", "Chagua picha kwanza", "Inachakata...", "Inaondoa mandhari..."),
        "fil" to AppStrings("Photo Resizer", "Gallery", "Camera", "Tanggalin ang BG", "Mag-upload", "Piliin ang Wika", "Free", "Lapad", "Taas", "DPI", "Target KB", "I-apply", "Kanselahin", "I-save JPG", "I-save PDF", "Gallery Background", "Pumili muna ng litrato", "Pinoproseso...", "Tinatanggal ang BG...")
    )

    fun get(code: String): AppStrings = map[code] ?: en
}

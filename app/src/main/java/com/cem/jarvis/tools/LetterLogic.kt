package com.cem.jarvis.tools

data class LetterInput(
    val name: String,
    val city: String,
    val phone: String,
    val email: String,
    val education: String,
    val kpss: String,
    val certificates: List<String>,
    val institution: String,
    val role: String,
    val highlight: String,
    val date: String
)

enum class LetterTone(val label: String) { PUBLIC("Kamu"), CORPORATE("Kurumsal"), CONCISE("Kısa") }

/** Yalnız kullanıcının verdiği bilgiler yazılır; boş alan için deneyim veya belge uydurulmaz. */
object CoverLetter {
    private val tr = java.util.Locale("tr", "TR")

    fun generate(input: LetterInput, tone: LetterTone): String {
        val name = input.name.trim().ifBlank { "[Ad Soyad]" }
        val institution = input.institution.trim().ifBlank { "[Kurum]" }
        val role = input.role.trim().ifBlank { "[Pozisyon]" }
        val education = input.education.trim()
        val kpss = input.kpss.trim()
        val certificates = input.certificates.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(4)
        val highlight = input.highlight.trim()
        val contact = listOf(input.city, input.phone, input.email).map { it.trim() }
            .filter { it.isNotEmpty() }.joinToString(" · ")

        val background = listOfNotNull(
            education.takeIf { it.isNotEmpty() }?.let { "$it mezunuyum." },
            kpss.takeIf { it.isNotEmpty() }?.let { "Sınav sonucum: $it." }
        ).joinToString(" ")

        val parts = ArrayList<String>()
        fun add(vararg lines: String) {
            if (parts.isNotEmpty()) parts.add("")
            parts.addAll(lines)
        }
        when (tone) {
            LetterTone.PUBLIC -> {
                add("${institution.uppercase(tr)}", "İnsan Kaynakları / Personel Başvuru Komisyonu Başkanlığına,")
                add(input.date)
                add("Konu: $role başvurusu hakkında")
                add("Kurumunuz tarafından yayımlanan $role alım ilanına başvurmak istiyorum. İlanda belirtilen genel ve özel şartları inceledim.")
            }
            LetterTone.CORPORATE -> {
                add(input.date)
                add("Sayın $institution İnsan Kaynakları Ekibi,")
                add("$role ilanınızı ilgiyle inceledim ve ekibinize katkı sağlamak istiyorum.")
            }
            LetterTone.CONCISE -> {
                add(input.date)
                add("Sayın $institution Yetkilisi,")
                add("$role pozisyonu için başvurumu iletiyorum.")
            }
        }
        if (background.isNotEmpty()) add(background)
        if (certificates.isNotEmpty()) add("Belge ve eğitimlerim: ${certificates.joinToString(", ")}.")
        if (highlight.isNotEmpty()) add(highlight)
        add(
            when (tone) {
                LetterTone.PUBLIC -> "Başvurumun değerlendirilmesini arz ederim."
                LetterTone.CORPORATE -> "Uygun görmeniz halinde bir görüşmede ayrıntıları paylaşmaktan memnuniyet duyarım."
                LetterTone.CONCISE -> "Ayrıntıları görüşmede paylaşabilirim."
            }
        )
        add(*listOf("Saygılarımla,", name, contact).filter { it.isNotEmpty() }.toTypedArray())
        return parts.joinToString("\n")
    }
}

data class InterviewQuestion(val category: String, val question: String, val hint: String, val seconds: Int)

object Interview {
    val questions: List<InterviewQuestion> = listOf(
        InterviewQuestion("Kamu / Komisyon", "Bize kısaca kendinizi, eğitiminizi ve bu kamu kurumunu neden tercih ettiğinizi anlatır mısınız?", "Kısa kronolojik özet (eğitim, varsa deneyim/sertifika), ardından kurumun görev alanına dair somut bir bilgiyle neden başvurduğunuzu bağlayın.", 90),
        InterviewQuestion("Kamu / Komisyon", "Vatandaş veya başvuru sahibiyle yaşanan gergin bir iletişim durumunu nasıl yönetirsiniz?", "Sakin kalma, aktif dinleme, mevzuat çerçevesinde açık ve çözüm odaklı bilgilendirme ile gerektiğinde üst amire doğru yönlendirme adımlarını vurgulayın.", 120),
        InterviewQuestion("Kamu / Komisyon", "657 sayılı Devlet Memurları Kanunu’nda tarafsızlık ve gizlilik ilkeleri günlük işinizde ne ifade eder?", "Eşit hizmet sunumu, kişisel veri ve resmî evrak güvenliği, çıkar çatışmasından kaçınma kavramlarını somut örneklerle açıklayın.", 90),
        InterviewQuestion("Kamu / Komisyon", "Aynı anda yetişmesi gereken iki acil resmî evrak/iş geldiğinde önceliği nasıl belirlersiniz?", "Yasal süre, etki alanı ve amir bilgilendirmesi kriterlerini sıralayarak planlı yaklaşımınızı gösterin.", 90),
        InterviewQuestion("Davranışsal (STAR)", "Ekip içinde fikir ayrılığı yaşadığınız bir durumu ve nasıl çözüme ulaştırdığınızı anlatın.", "STAR: Durum (ne oldu), Görev (rolünüz), Aksiyon (dinleme ve ortak zemin kurma), Sonuç (ölçülebilir veya olumlu çıktı).", 120),
        InterviewQuestion("Davranışsal (STAR)", "Geçmişte yaptığınız bir hatayı fark ettiğinizde ne yaptınız ve bundan ne öğrendiniz?", "Suçu başkasına atmadan sorumluluk alma, hızlı düzeltme adımı ve hatanın tekrarlanmaması için kurduğunuz kontrol mekanizmasını paylaşın.", 120),
        InterviewQuestion("Davranışsal (STAR)", "Zaman baskısı altında başarıyla tamamladığınız bir görevi örnek verebilir misiniz?", "İşi küçük parçalara bölme, gereksiz detayları eleme ve zamanında teslim etme adımlarını netleştirin.", 120),
        InterviewQuestion("Mesleki ve Ofis", "Ofis programları, elektronik tablo ve dijital belge yönetimi konularında hangi düzeydesiniz?", "Somut araç ve işlemlerden bahsedin (ör. Excel formülleri/filtreleme, Word resmî yazı düzeni, PDF arşivleme ve e-Devlet/EBYS mantığı).", 90),
        InterviewQuestion("Mesleki ve Ofis", "Veri doğruluğundan emin olmadığınız bir raporla karşılaştığınızda hangi kontrolleri yaparsınız?", "Kaynak doğrulama, çapraz kontrol, tarih/birim uyumu ve belirsizlik durumunda şeffaf not düşme yaklaşımınızı anlatın.", 90),
        InterviewQuestion("Mesleki ve Ofis", "Yeni bir yazılım veya iş sürecini kısa sürede öğrenmeniz gerekse nasıl bir yol izlersiniz?", "Resmî kılavuz/doküman tarama, temel senaryolarla pratik yapma, kısa notlar çıkarma ve ekip deneyiminden yararlanma.", 90),
        InterviewQuestion("İK ve Motivasyon", "Güçlü yönleriniz ve geliştirmeye açık olduğunu düşündüğünüz bir alan nedir?", "Güçlü yönleri somut kanıtla destekleyin. Gelişim alanı olarak ise aktif olarak üzerine çalıştığınız gerçek bir konuyu ve aldığınız aksiyonu anlatın.", 90),
        InterviewQuestion("İK ve Motivasyon", "Önümüzdeki 2-3 yıl içinde kendinizi mesleki olarak nerede görüyorsunuz?", "Pozisyonda uzmanlaşma, kurum içinde sorumluluk alma ve eğitim/sertifika hedefleriyle gerçekçi bir yol haritası çizin.", 90),
        InterviewQuestion("İK ve Motivasyon", "Bu pozisyon veya çalışma düzeni hakkında bize sormak istediğiniz bir soru var mı?", "İlk 90 gündeki öncelikler, ekip çalışma düzeni, performans beklentisi veya eğitim olanakları hakkında 1-2 nitelikli soru hazırlayın.", 60)
    )
}

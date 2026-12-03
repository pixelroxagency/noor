package io.pixelrox.noor.ui.others

import android.net.Uri

/**
 * Islamic landmarks by country — a built-in starter list (no network
 * needed). The user picks a country first, then sees its places; each
 * place has a Google Maps link that opens the place directly in the
 * Google Maps app (or browser when the app is not installed).
 *
 * Map links use Google's search URL with the place name + city, so the
 * link resolves to the right place even without stored coordinates.
 */
data class LandmarkPlace(
    val name: String,
    val city: String,
    /** One-line Bengali description. */
    val descriptionBn: String,
) {
    fun mapsUrl(): String =
        "https://www.google.com/maps/search/?api=1&query=" +
            Uri.encode("$name, $city")
}

data class LandmarkCountry(
    val nameBn: String,
    val nameEn: String,
    val places: List<LandmarkPlace>,
)

val LANDMARK_COUNTRIES = listOf(
    LandmarkCountry(
        "সৌদি আরব", "Saudi Arabia",
        listOf(
            LandmarkPlace("Masjid al-Haram", "Makkah", "ইসলামের সবচেয়ে পবিত্র মসজিদ; কাবা শরিফ এখানেই।"),
            LandmarkPlace("Kaaba", "Makkah", "মুসলমানদের কিবলা; তাওয়াফ এখানেই করা হয়।"),
            LandmarkPlace("Masjid an-Nabawi", "Madinah", "নবী (সা.)-এর মসজিদ; রওজা শরিফ এখানে।"),
            LandmarkPlace("Quba Mosque", "Madinah", "ইসলামের প্রথম মসজিদ; এখানে দুই রাকাত নামাজে ওমরাহর সওয়াব।"),
            LandmarkPlace("Jabal al-Noor", "Makkah", "হেরা গুহা এই পাহাড়ে; এখানেই প্রথম ওহি নাজিল হয়।"),
        ),
    ),
    LandmarkCountry(
        "বাংলাদেশ", "Bangladesh",
        listOf(
            LandmarkPlace("Baitul Mukarram National Mosque", "Dhaka", "বাংলাদেশের জাতীয় মসজিদ; ঢাকার প্রাণকেন্দ্রে।"),
            LandmarkPlace("Star Mosque", "Dhaka", "তারা মসজিদ; নকশা করা চীনামাটির টাইলসের জন্য বিখ্যাত।"),
            LandmarkPlace("Sixty Dome Mosque", "Bagerhat", "ষাট গম্বুজ মসজিদ; ইউনেস্কো বিশ্ব ঐতিহ্য।"),
            LandmarkPlace("Lalbagh Fort", "Dhaka", "মুঘল দুর্গ; ভেতরে মসজিদ ও সমাধি রয়েছে।"),
            LandmarkPlace("Kusumba Mosque", "Naogaon", "পাথরের তৈরি প্রাচীন মসজিদ; 'বাংলার কালো রত্ন'।"),
        ),
    ),
    LandmarkCountry(
        "তুরস্ক", "Türkiye",
        listOf(
            LandmarkPlace("Hagia Sophia Grand Mosque", "Istanbul", "প্রায় ১৫০০ বছরের পুরোনো স্থাপত্য; একসময় গির্জা, এখন মসজিদ।"),
            LandmarkPlace("Blue Mosque", "Istanbul", "সুলতান আহমেদ মসজিদ; নীল টাইলসের জন্য বিখ্যাত।"),
            LandmarkPlace("Süleymaniye Mosque", "Istanbul", "স্থপতি সিনানের শ্রেষ্ঠ কাজ; অটোমান স্থাপত্যের নিদর্শন।"),
            LandmarkPlace("Eyüp Sultan Mosque", "Istanbul", "সাহাবি আবু আইয়ুব আনসারি (রা.)-এর মাজার এখানে।"),
            LandmarkPlace("Selimiye Mosque", "Edirne", "সিনানের নিজের 'শ্রেষ্ঠ কাজ'; ইউনেস্কো বিশ্ব ঐতিহ্য।"),
        ),
    ),
    LandmarkCountry(
        "মিসর", "Egypt",
        listOf(
            LandmarkPlace("Al-Azhar Mosque", "Cairo", "হাজার বছরের পুরোনো মসজিদ ও বিশ্ববিদ্যালয়; সুন্নি ইসলামের প্রাণকেন্দ্র।"),
            LandmarkPlace("Mosque of Ibn Tulun", "Cairo", "কায়রোর প্রাচীনতম টিকে থাকা মসজিদ (৯ম শতাব্দী)।"),
            LandmarkPlace("Mosque of Muhammad Ali", "Cairo", "দুর্গের ভেতরে সাদা পাথরের মসজিদ; 'অ্যালাবাস্টার মসজিদ'।"),
            LandmarkPlace("Al-Hussein Mosque", "Cairo", "হজরত হোসাইন (রা.)-এর মাজার এখানে বলে বিশ্বাস করা হয়।"),
            LandmarkPlace("Mosque of Amr ibn al-As", "Cairo", "আফ্রিকার প্রথম মসজিদ; সাহাবি আমর ইবনুল আস (রা.) নির্মাণ করেন।"),
        ),
    ),
    LandmarkCountry(
        "ফিলিস্তিন", "Palestine",
        listOf(
            LandmarkPlace("Al-Aqsa Mosque", "Jerusalem", "ইসলামের তৃতীয় পবিত্রতম মসজিদ; প্রথম কিবলা।"),
            LandmarkPlace("Dome of the Rock", "Jerusalem", "সোনালি গম্বুজ; মিরাজের সঙ্গে জড়িত পবিত্র শিলা এখানে।"),
            LandmarkPlace("Ibrahimi Mosque", "Hebron", "হজরত ইব্রাহিম (আ.)-এর মাজার; পৃথিবীর প্রাচীনতম উপাসনালয়গুলোর একটি।"),
            LandmarkPlace("Mosque of Omar", "Jerusalem", "খলিফা ওমর (রা.)-এর নামে; আকসা চত্বরের পাশে।"),
            LandmarkPlace("Bilal ibn Rabah Mosque", "Bethlehem", "হজরত বিলাল (রা.)-এর নামে নামকরণ করা মসজিদ।"),
        ),
    ),
    LandmarkCountry(
        "পাকিস্তান", "Pakistan",
        listOf(
            LandmarkPlace("Faisal Mosque", "Islamabad", "বিশ্বের অন্যতম বড় মসজিদ; মারগাল্লা পাহাড়ের পাদদেশে।"),
            LandmarkPlace("Badshahi Mosque", "Lahore", "মুঘল সম্রাট আওরঙ্গজেবের নির্মিত বিশাল মসজিদ।"),
            LandmarkPlace("Shah Jahan Mosque", "Thatta", "শাহজাহানের নির্মিত; ৯৩টি গম্বুজ ও টাইলসের কাজ বিখ্যাত।"),
            LandmarkPlace("Wazir Khan Mosque", "Lahore", "সপ্তদশ শতাব্দীর রঙিন টাইলসের মসজিদ।"),
            LandmarkPlace("Data Darbar", "Lahore", "হজরত আলি হুজওয়েরি (রা.)-এর দরগাহ; লাহোরের সবচেয়ে বড় দরগাহ।"),
        ),
    ),
    LandmarkCountry(
        "ভারত", "India",
        listOf(
            LandmarkPlace("Taj Mahal", "Agra", "সম্রাট শাহজাহানের নির্মিত; বিশ্বের সপ্তাশ্চর্যের একটি।"),
            LandmarkPlace("Jama Masjid", "Delhi", "ভারতের বৃহত্তম মসজিদ; শাহজাহানের নির্মিত।"),
            LandmarkPlace("Ajmer Sharif Dargah", "Ajmer", "খাজা মঈনুদ্দিন চিশতি (রহ.)-এর দরগাহ।"),
            LandmarkPlace("Haji Ali Dargah", "Mumbai", "সমুদ্রের মাঝখানে অবস্থিত বিখ্যাত দরগাহ।"),
            LandmarkPlace("Bara Imambara", "Lucknow", "বিশ্বের অন্যতম বড় হলঘর; ভুলভুলাইয়ার জন্য বিখ্যাত।"),
        ),
    ),
    LandmarkCountry(
        "ইন্দোনেশিয়া", "Indonesia",
        listOf(
            LandmarkPlace("Istiqlal Mosque", "Jakarta", "দক্ষিণ-পূর্ব এশিয়ার বৃহত্তম মসজিদ।"),
            LandmarkPlace("Baiturrahman Grand Mosque", "Banda Aceh", "আচেহর প্রতীক; সুনামিতে অক্ষত থাকা মসজিদ।"),
            LandmarkPlace("Great Mosque of Central Java", "Semarang", "ছয়টি ছাতা আকৃতির মিনার ও বিশাল প্রাঙ্গণ।"),
            LandmarkPlace("Sunan Ampel Mosque", "Surabaya", "ওলি সঙ্গোর এক সদস্যের মসজিদ; ১৫ শতাব্দীর।"),
            LandmarkPlace("Al-Akbar National Mosque", "Surabaya", "ইন্দোনেশিয়ার দ্বিতীয় বৃহত্তম মসজিদ।"),
        ),
    ),
    LandmarkCountry(
        "মালয়েশিয়া", "Malaysia",
        listOf(
            LandmarkPlace("National Mosque", "Kuala Lumpur", "মালয়েশিয়ার জাতীয় মসজিদ; ৭৩ মিটার উঁচু মিনার।"),
            LandmarkPlace("Putra Mosque", "Putrajaya", "গোলাপি গম্বুজের মসজিদ; পুত্রাজায়া লেকের ধারে।"),
            LandmarkPlace("Crystal Mosque", "Kuala Terengganu", "কাচ ও ইস্পাতের তৈরি আধুনিক মসজিদ।"),
            LandmarkPlace("Sultan Abdul Samad Jamek Mosque", "Kuala Lumpur", "কুয়ালালামপুরের প্রাচীনতম মসজিদ; দুই নদীর সঙ্গমে।"),
            LandmarkPlace("Ubudiah Mosque", "Kuala Kangsar", "মালয়েশিয়ার সবচেয়ে সুন্দর মসজিদগুলোর একটি।"),
        ),
    ),
    LandmarkCountry(
        "মরক্কো", "Morocco",
        listOf(
            LandmarkPlace("Hassan II Mosque", "Casablanca", "বিশ্বের অন্যতম বৃহত্তম মসজিদ; সমুদ্রের ধারে ২১০ মিটার মিনার।"),
            LandmarkPlace("Koutoubia Mosque", "Marrakech", "মারাকেশের প্রতীক; ১২ শতাব্দীর মিনার।"),
            LandmarkPlace("University of al-Qarawiyyin", "Fes", "বিশ্বের প্রাচীনতম বিশ্ববিদ্যালয় (৮৫৯ খ্রিষ্টাব্দ)।"),
            LandmarkPlace("Ben Youssef Madrasa", "Marrakech", "মরক্কোর বৃহত্তম মাদ্রাসা; অসাধারণ খোদাইয়ের কাজ।"),
            LandmarkPlace("Hassan Tower", "Rabat", "অসমাপ্ত মিনার; রাবাতের প্রতীকী স্থাপনা।"),
        ),
    ),
)

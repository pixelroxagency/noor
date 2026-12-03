package io.pixelrox.noor.ui.others

/**
 * Hajj & Umrah guide data — Bengali steps with a short English summary
 * per step, matching the web app's guide. This is a short guide only;
 * travellers should learn the full rites from a qualified scholar.
 */
data class HajjStep(
    val titleBn: String,
    val titleEn: String,
    val descriptionBn: String,
    val descriptionEn: String,
)

val HAJJ_STEPS = listOf(
    HajjStep(
        "ইহরাম",
        "Ihram",
        "মীকাত থেকে ইহরাম বাঁধা, নিয়ত করা ও তালবিয়াহ পড়া।",
        "Enter ihram at the miqat, make the intention and recite the Talbiyah.",
    ),
    HajjStep(
        "তাওয়াফ",
        "Tawaf",
        "কাবা শরীফের চারপাশে সাত চক্কর তাওয়াফ করা।",
        "Circle the Kaaba seven times.",
    ),
    HajjStep(
        "সাঈ",
        "Sa'i",
        "সাফা ও মারওয়া পাহাড়ের মধ্যে সাতবার সাঈ করা।",
        "Walk seven times between Safa and Marwa.",
    ),
    HajjStep(
        "মিনা",
        "Mina",
        "৮ জিলহজ মিনায় গিয়ে অবস্থান করা ও নামাজ আদায় করা।",
        "Stay in Mina on 8 Dhul-Hijjah and pray there.",
    ),
    HajjStep(
        "আরাফাত",
        "Arafat",
        "৯ জিলহজ আরাফাতের ময়দানে অবস্থান করা — হজের মূল রুকন।",
        "Stand on the plain of Arafat on 9 Dhul-Hijjah — the core rite of Hajj.",
    ),
    HajjStep(
        "মুজদালিফা",
        "Muzdalifah",
        "আরাফাত থেকে মুজদালিফায় রাত কাটানো ও পাথর সংগ্রহ করা।",
        "Spend the night in Muzdalifah and collect pebbles.",
    ),
    HajjStep(
        "পাথর নিক্ষেপ",
        "Stoning (Rami)",
        "জামারাতে পাথর নিক্ষেপ করা ও কুরবানি দেওয়া।",
        "Stone the Jamarat and offer the sacrifice.",
    ),
    HajjStep(
        "বিদায়ী তাওয়াফ",
        "Farewell Tawaf",
        "মক্কা ছাড়ার আগে শেষ তাওয়াফ করা।",
        "Perform the farewell Tawaf before leaving Makkah.",
    ),
)

val UMRAH_STEPS = listOf(
    HajjStep(
        "ইহরাম",
        "Ihram",
        "মীকাত থেকে উমরাহর নিয়তে ইহরাম বাঁধা।",
        "Enter ihram at the miqat with the intention of Umrah.",
    ),
    HajjStep(
        "তাওয়াফ",
        "Tawaf",
        "কাবা শরীফের চারপাশে সাত চক্কর তাওয়াফ করা।",
        "Circle the Kaaba seven times.",
    ),
    HajjStep(
        "সাঈ",
        "Sa'i",
        "সাফা ও মারওয়ার মধ্যে সাতবার সাঈ করা।",
        "Walk seven times between Safa and Marwa.",
    ),
    HajjStep(
        "চুল কাটা",
        "Shaving / trimming hair",
        "সাঈ শেষে চুল কেটে বা ছেঁটে ইহরাম থেকে বের হওয়া।",
        "Shave or trim the hair to exit ihram after Sa'i.",
    ),
)

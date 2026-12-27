package com.example.ui.atlas

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Immutable
import com.example.R

@Immutable
data class VisualAtlasSlide(
    val id: String,
    @param:DrawableRes val drawableRes: Int,
    val title: String,
    val caption: String,
    val skinToneNote: String
)

@Immutable
data class VisualAtlasEntry(
    val id: String,
    val conditionTitle: String,
    val lesionClass: String,
    val visualOverview: String,
    val keyVisualHallmarks: List<String>,
    val typicalDistribution: String,
    val indianSkinToneNote: String,
    val visualDifferentials: List<String>,
    val illustrationNotice: String,
    val slides: List<VisualAtlasSlide>
) {
    val primarySlide: VisualAtlasSlide get() = slides.first()
}

/**
 * Lightweight, zero-I/O registry mapping main OPD dermatology protocols and BODHI
 * condition profiles to curated offline clinical visual references.
 */
object ClinicalVisualAtlasRegistry {

    private const val DEFAULT_AI_DIAGRAM_NOTICE =
        "AI-generated clinical medical diagram for educational visual reference"

    val entries: List<VisualAtlasEntry> = listOf(
        VisualAtlasEntry(
            id = "derm_tinea",
            conditionTitle = "Tinea Corporis & Tinea Cruris",
            lesionClass = "Annular Scaly Plaque",
            visualOverview = "Well-demarcated ring-shaped (annular) plaques expanding centrifugally with a raised, scaly, active outer rim and relatively quiet central clearing on trunk or groin folds.",
            keyVisualHallmarks = listOf(
                "Raised, scaly, active erythematous-violaceous advancing border",
                "Central clearing with residual post-inflammatory hyperpigmentation",
                "Confluent or arcuate polycyclic rings in groin folds (Tinea cruris)"
            ),
            typicalDistribution = "Trunk, waist/belt line, axillae, inner thighs, and inguinal folds",
            indianSkinToneNote = "On Fitzpatrick IV–V skin, active borders often look dusky brown-violaceous with fine peripheral scaling rather than bright pink erythema; prior steroid cream use blurs the crisp border (tinea incognito).",
            visualDifferentials = listOf(
                "Nummular eczema (uniform scaling without central clearing)",
                "Psoriasis (thick silvery micaceous scale)",
                "Erythrasma (uniform velvety reddish-brown inguinal patch)"
            ),
            illustrationNotice = DEFAULT_AI_DIAGRAM_NOTICE,
            slides = listOf(
                VisualAtlasSlide(
                    id = "tinea_overview",
                    drawableRes = R.drawable.img_derm_tinea,
                    title = "Tinea Corporis & Cruris Morphology",
                    caption = "Annular plaque with active scaly edge, central clearing, and trunk/groin fold distribution.",
                    skinToneNote = "Fitzpatrick IV Indian skin"
                )
            )
        ),
        VisualAtlasEntry(
            id = "derm_scabies",
            conditionTitle = "Scabies Infestation",
            lesionClass = "Burrows & Excoriated Papules",
            visualOverview = "Intensely pruritic symmetric eruption of tiny erythematous-brown papules, delicate linear S-shaped burrows, and scratch excoriations concentrated in flexural folds and finger webs.",
            keyVisualHallmarks = listOf(
                "Short wavy or S-shaped greyish-brown linear burrows (pathognomonic)",
                "Pinpoint excoriated papules and crusts from nocturnal scratching",
                "Classic sparing of the face and scalp in immunocompetent adults"
            ),
            typicalDistribution = "Interdigital finger webs, flexor wrists, anterior axillary folds, periumbilical waist, and groin",
            indianSkinToneNote = "Burrows appear as subtle dark-grey or hyperpigmented threads on medium-brown skin; secondary eczematization or impetiginization is common in delayed OPD presentations.",
            visualDifferentials = listOf(
                "Papular urticaria / insect bites (exposed limbs, no finger-web burrows)",
                "Atopic or contact dermatitis (broader poorly demarcated plaques)",
                "Folliculitis (follicle-centered pustules)"
            ),
            illustrationNotice = DEFAULT_AI_DIAGRAM_NOTICE,
            slides = listOf(
                VisualAtlasSlide(
                    id = "scabies_overview",
                    drawableRes = R.drawable.img_derm_scabies,
                    title = "Scabies Burrows & Distribution",
                    caption = "Interdigital web and wrist burrows alongside classic symmetric flexural body mapping.",
                    skinToneNote = "Fitzpatrick IV Indian skin"
                )
            )
        ),
        VisualAtlasEntry(
            id = "derm_herpes_zoster",
            conditionTitle = "Herpes Zoster (Shingles)",
            lesionClass = "Unilateral Dermatomal Vesicles",
            visualOverview = "Tightly grouped crops of clear-to-cloudy vesicles on a dusky erythematous-violaceous base arranged strictly along a single unilateral sensory dermatome without crossing the anatomical midline.",
            keyVisualHallmarks = listOf(
                "Grouped umbilicated vesicles ('dew drops on a rose petal') coalescing into pustules",
                "Strictly unilateral band following one thoracic, lumbar, or trigeminal dermatome",
                "Sharp anatomical cutoff at the dorsal or ventral midline"
            ),
            typicalDistribution = "Unilateral thoracic band (most common), cervical, lumbar, or ophthalmic V1 dermatome",
            indianSkinToneNote = "The underlying inflammatory flare reads as dusky plum or dark violaceous on Fitzpatrick IV–V skin; healing crusts frequently leave temporary hyper- or hypopigmented dermatomal scars.",
            visualDifferentials = listOf(
                "Herpes simplex (smaller recurrent cluster, usually non-dermatomal)",
                "Paederus / irritant contact dermatitis (linear kissing lesions without true dermatome)",
                "Impetigo (golden crusts, crosses midline)"
            ),
            illustrationNotice = DEFAULT_AI_DIAGRAM_NOTICE,
            slides = listOf(
                VisualAtlasSlide(
                    id = "zoster_overview",
                    drawableRes = R.drawable.img_derm_zoster,
                    title = "Unilateral Dermatomal Zoster",
                    caption = "Grouped vesicles on a dusky base confined to a single unilateral dermatome stopping at midline.",
                    skinToneNote = "Fitzpatrick IV Indian skin"
                )
            )
        ),
        VisualAtlasEntry(
            id = "derm_acute_urticaria",
            conditionTitle = "Acute Urticaria (Hives)",
            lesionClass = "Transient Edematous Wheals",
            visualOverview = "Circumscribed, elevated, pale-to-skin-toned dermal wheals surrounded by a dusky erythematous flare, migrating across sites with each individual lesion resolving cleanly within 24 hours.",
            keyVisualHallmarks = listOf(
                "Raised, smooth, blanchable edematous wheals without surface scale or crust",
                "Pale central dermal edema ringed by a reactive surrounding flare",
                "Linear wheal-and-flare streak on firm stroking (dermographism)"
            ),
            typicalDistribution = "Anywhere on trunk, limbs, or face; individual wheals shift location within 24 hours",
            indianSkinToneNote = "Instead of bright pink-red wheals, Indian skin tones show pale/skin-colored raised plaques bordered by a subtle dusky maroon or hyperemic halo.",
            visualDifferentials = listOf(
                "Urticarial vasculitis (wheals persist >24h, painful, leave bruising)",
                "Erythema multiforme (fixed targetoid lesions with dusky center)",
                "Acute contact dermatitis (epidermal vesicles, scale, fixed site)"
            ),
            illustrationNotice = DEFAULT_AI_DIAGRAM_NOTICE,
            slides = listOf(
                VisualAtlasSlide(
                    id = "urticaria_overview",
                    drawableRes = R.drawable.img_derm_urticaria,
                    title = "Acute Urticaria Wheals & Flare",
                    caption = "Pale central edematous wheals, dusky surrounding flare, and transient <24h migratory pattern.",
                    skinToneNote = "Fitzpatrick IV Indian skin"
                )
            )
        ),
        VisualAtlasEntry(
            id = "derm_impetigo",
            conditionTitle = "Impetigo / Bacterial Pyoderma",
            lesionClass = "Honey-Colored Crusted Erosions",
            visualOverview = "Superficial fragile vesicles and pustules that rupture early to leave characteristic thick, layered golden honey-colored crusts on a mildly dusky erythematous base with small satellite pustules.",
            keyVisualHallmarks = listOf(
                "Thick, stuck-on golden or honey-yellow crusts over shallow erosions",
                "Fragile thin-roofed vesicles/pustules at the advancing rim",
                "Auto-inoculated satellite papulopustules around the primary plaque"
            ),
            typicalDistribution = "Perioral/lower face, jawline, exposed forearms, and lower legs (often after minor abrasions or insect bites)",
            indianSkinToneNote = "The surrounding erythema appears muted dusky-brown rather than bright red, making the golden-yellow crust the clearest rapid diagnostic anchor.",
            visualDifferentials = listOf(
                "Tinea faciei (scaly active ring border, minimal yellow crusting)",
                "Herpes simplex (tightly grouped painful vesicles before crusting)",
                "Eczema with secondary infection (underlying dry fissured plaque)"
            ),
            illustrationNotice = DEFAULT_AI_DIAGRAM_NOTICE,
            slides = listOf(
                VisualAtlasSlide(
                    id = "impetigo_overview",
                    drawableRes = R.drawable.img_derm_impetigo,
                    title = "Impetigo Honey-Crust Morphology",
                    caption = "Layered golden honey-colored crusts, fragile ruptured vesicles, and satellite pustules.",
                    skinToneNote = "Fitzpatrick IV Indian skin"
                )
            )
        )
    )

    private val entryById: Map<String, VisualAtlasEntry> = entries.associateBy { it.id }

    fun findForCondition(rawName: String?, specialtyOrCategory: String? = null): VisualAtlasEntry? {
        val norm = rawName
            ?.trim()
            ?.lowercase()
            ?.replace(Regex("\\s+"), " ")
            ?: return null
        if (norm.isEmpty()) return null

        val specNorm = specialtyOrCategory?.trim()?.lowercase().orEmpty()
        val isNonDermNailOrScalpTinea = norm.contains("unguium") ||
            norm.contains("nail") ||
            norm.contains("capitis") ||
            norm.contains("pedis") ||
            norm.contains("manuum") ||
            norm.contains("barbae")

        return when {
            (norm.contains("tinea") && !isNonDermNailOrScalpTinea) ||
                norm.contains("ringworm") ||
                norm.contains("ring worm") ||
                norm.contains("dermatophyt") -> entryById["derm_tinea"]

            norm.contains("scabies") -> entryById["derm_scabies"]

            norm.contains("herpes zoster") ||
                norm.contains("zoster") ||
                norm.contains("shingles") -> entryById["derm_herpes_zoster"]

            norm.contains("urticaria") -> entryById["derm_acute_urticaria"]

            norm.contains("impetigo") && !norm.contains("bullous") -> entryById["derm_impetigo"]

            // Allow exact match on pyoderma only when categorized under Dermatology
            norm.contains("pyoderma") && specNorm.contains("dermat") -> entryById["derm_impetigo"]

            else -> null
        }
    }
}

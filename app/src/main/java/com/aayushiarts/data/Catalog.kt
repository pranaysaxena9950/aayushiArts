package com.aayushiarts.data

/**
 * EDIT THIS FILE to change shop details, products and rates.
 * All money is in paise (100 paise = ₹1). The rates below are SAMPLES, not real prices.
 */
object ShopInfo {
    const val NAME = "Aayushi Arts"

    /** Country code + number, digits only, e.g. "919876543210". Blank = customer picks the chat. */
    const val WHATSAPP_NUMBER = ""

    /** Part of the total that is paid online for cash on delivery. The same number is in firestore.rules. */
    const val COD_ADVANCE_PERCENT = 30

    /** GST added to every order. 0 = no GST line. A product can have its own rate, see [Product.gstPercent]. */
    const val GST_PERCENT = 18

    // Courier charge by weight, same for all of India.
    const val COURIER_STEP_GRAMS = 500
    const val COURIER_FIRST_STEP = 60_00L
    const val COURIER_NEXT_STEP = 40_00L
}

/** [extraPercent] is added to the rate, and is negative for a cheaper choice. [note] shows while it is chosen. */
data class Choice(val label: String, val extraPercent: Int = 0, val note: String? = null)

/** [onlyIf] is a choice of an earlier group. This group is only asked, and only counts, while that is chosen. */
data class OptionGroup(val name: String, val choices: List<Choice>, val onlyIf: String? = null)

/** From [minQty] pieces upwards, each piece costs [ratePaise]. */
data class Slab(val minQty: Int, val ratePaise: Long)

sealed interface Pricing {
    /** Slabs must be in increasing order of quantity. The first one is the minimum order. */
    data class PerPiece(val slabs: List<Slab>, val gramsPerPiece: Double) : Pricing

    data class PerSqFt(val ratePaise: Long, val minSqFt: Double, val gramsPerSqFt: Double) : Pricing
}

data class Product(
    val id: String,
    val name: String,
    val description: String,
    /** Other names customers may type in the search. Never shown. */
    val searchWords: String,
    val pricing: Pricing,
    val options: List<OptionGroup>,
    val designFeePaise: Long,
    val gstPercent: Int = ShopInfo.GST_PERCENT,
)

object Catalog {
    private const val NEEDS_TSHIRT = "I need the T-shirt"

    private val sides = OptionGroup(
        "Printing", listOf(Choice("Single side"), Choice("Both sides", 40))
    )

    val products = listOf(
        Product(
            id = "visiting_card",
            name = "Visiting cards",
            description = "Business cards in matte, glossy or premium finish",
            searchWords = "visiting business card",
            pricing = Pricing.PerPiece(
                listOf(Slab(100, 2_50), Slab(500, 1_50), Slab(1000, 1_00)), gramsPerPiece = 1.5
            ),
            options = listOf(
                sides,
                OptionGroup(
                    "Finish",
                    listOf(Choice("Glossy"), Choice("Matte", 15), Choice("Premium textured", 60))
                ),
            ),
            designFeePaise = 150_00,
        ),
        Product(
            id = "marriage_card",
            name = "Marriage cards",
            description = "Wedding invitations with envelope",
            searchWords = "marriage wedding shadi invitation invite card",
            pricing = Pricing.PerPiece(
                listOf(Slab(50, 25_00), Slab(200, 18_00), Slab(500, 14_00)), gramsPerPiece = 40.0
            ),
            options = listOf(
                OptionGroup(
                    "Style",
                    listOf(Choice("Classic"), Choice("Foil printed", 40), Choice("Box card", 150))
                ),
                OptionGroup(
                    "Inserts",
                    listOf(Choice("1 insert"), Choice("2 inserts", 15), Choice("3 inserts", 30))
                ),
            ),
            designFeePaise = 500_00,
        ),
        Product(
            id = "flex",
            name = "Flex banner",
            description = "Shop boards, events and hoardings in any size",
            searchWords = "flex banner hoarding poster board vinyl",
            pricing = Pricing.PerSqFt(ratePaise = 15_00, minSqFt = 6.0, gramsPerSqFt = 32.0),
            options = listOf(
                OptionGroup(
                    "Material",
                    listOf(Choice("Normal flex"), Choice("Star flex", 60), Choice("Vinyl", 130))
                ),
            ),
            designFeePaise = 200_00,
        ),
        Product(
            id = "id_card",
            name = "ID cards",
            description = "PVC cards for schools, offices and events",
            searchWords = "id identity icard school office card",
            pricing = Pricing.PerPiece(
                listOf(Slab(10, 60_00), Slab(50, 45_00), Slab(200, 35_00)), gramsPerPiece = 6.0
            ),
            options = listOf(
                sides,
                OptionGroup(
                    "Accessories",
                    listOf(Choice("Card only"), Choice("With holder", 20), Choice("Holder + lanyard", 50))
                ),
            ),
            designFeePaise = 150_00,
        ),
        Product(
            id = "pamphlet",
            name = "Pamphlets",
            description = "Flyers and leaflets for promotion",
            searchWords = "pamphlet flyer leaflet brochure",
            pricing = Pricing.PerPiece(
                listOf(Slab(500, 2_00), Slab(1000, 1_40), Slab(5000, 90)), gramsPerPiece = 3.0
            ),
            options = listOf(
                sides,
                OptionGroup("Size", listOf(Choice("A5"), Choice("A4", 80))),
            ),
            designFeePaise = 250_00,
        ),
        Product(
            id = "tshirt",
            name = "T-shirt printing",
            description = "Printed T-shirts for teams, events and shops",
            searchWords = "tshirt t shirt tee jersey uniform cloth",
            pricing = Pricing.PerPiece(
                listOf(Slab(1, 399_00), Slab(10, 299_00), Slab(50, 229_00)), gramsPerPiece = 200.0
            ),
            options = listOf(
                OptionGroup(
                    "T-shirt",
                    listOf(
                        Choice(NEEDS_TSHIRT),
                        Choice(
                            "I will provide the T-shirt", -60,
                            note = "You pay only for printing. Send or bring your T-shirts to our shop after we confirm the order.",
                        ),
                    )
                ),
                OptionGroup("Print", listOf(Choice("Front only"), Choice("Front and back", 30))),
                OptionGroup(
                    "Fabric", listOf(Choice("Polyester"), Choice("Cotton", 20), Choice("Polo with collar", 50)),
                    onlyIf = NEEDS_TSHIRT,
                ),
                OptionGroup(
                    "Size",
                    listOf(
                        Choice("S"), Choice("M", 3), Choice("L", 6), Choice("XL", 10), Choice("XXL", 20),
                        Choice("Mixed, I will list them in notes", 10),
                    ),
                    onlyIf = NEEDS_TSHIRT,
                ),
            ),
            designFeePaise = 200_00,
        ),
        Product(
            id = "mug",
            name = "Mug printing",
            description = "Photo and logo mugs for gifts and offices",
            searchWords = "mug cup coffee photo gift",
            pricing = Pricing.PerPiece(
                listOf(Slab(1, 249_00), Slab(12, 179_00), Slab(50, 139_00)), gramsPerPiece = 400.0
            ),
            options = listOf(
                OptionGroup("Type", listOf(Choice("White"), Choice("Coloured inside", 20), Choice("Magic mug", 60))),
                OptionGroup("Packing", listOf(Choice("Plain box"), Choice("Gift box", 20))),
            ),
            designFeePaise = 100_00,
        ),
        Product(
            id = "corporate_gift",
            name = "Corporate gifts",
            description = "Pens, bottles and gift sets with your logo",
            searchWords = "corporate office company gift pen bottle keychain set diwali",
            pricing = Pricing.PerPiece(
                listOf(Slab(10, 150_00), Slab(50, 120_00), Slab(200, 99_00)), gramsPerPiece = 300.0
            ),
            options = listOf(
                OptionGroup(
                    "Gift",
                    listOf(
                        Choice("Metal pen"), Choice("Keychain"), Choice("Steel bottle", 150),
                        Choice("Pen and diary set", 250), Choice("Full gift box", 500),
                    )
                ),
                OptionGroup("Logo", listOf(Choice("Printed"), Choice("Engraved", 25))),
            ),
            designFeePaise = 200_00,
        ),
        Product(
            id = "diary",
            name = "Diaries",
            description = "Office and new year diaries with your name or logo",
            searchWords = "diary diaries notebook planner new year office",
            pricing = Pricing.PerPiece(
                listOf(Slab(10, 220_00), Slab(50, 170_00), Slab(200, 135_00)), gramsPerPiece = 350.0
            ),
            options = listOf(
                OptionGroup("Cover", listOf(Choice("Hard cover"), Choice("Leather look", 40))),
                OptionGroup("Size", listOf(Choice("A5"), Choice("B5", 25))),
            ),
            designFeePaise = 200_00,
        ),
        Product(
            id = "calendar",
            name = "Calendars",
            description = "Wall and table calendars for your customers",
            searchWords = "calendar calender wall table desk new year",
            pricing = Pricing.PerPiece(
                listOf(Slab(25, 90_00), Slab(100, 60_00), Slab(500, 40_00)), gramsPerPiece = 150.0
            ),
            options = listOf(
                OptionGroup("Type", listOf(Choice("Wall, 6 pages"), Choice("Wall, 12 pages", 40), Choice("Table", 30))),
            ),
            designFeePaise = 300_00,
        ),
        Product(
            id = "sticker",
            name = "Stickers and labels",
            description = "Product labels, logo and packing stickers",
            searchWords = "sticker label packing logo round",
            pricing = Pricing.PerPiece(
                listOf(Slab(100, 3_00), Slab(500, 2_00), Slab(1000, 1_50)), gramsPerPiece = 1.0
            ),
            options = listOf(
                OptionGroup("Shape", listOf(Choice("Square"), Choice("Round", 10), Choice("Custom cut", 30))),
                OptionGroup("Material", listOf(Choice("Paper"), Choice("Waterproof", 50))),
            ),
            designFeePaise = 150_00,
        ),
        Product(
            id = "bill_book",
            name = "Bill books",
            description = "Bill, receipt and challan books with your shop name",
            searchWords = "bill book receipt invoice challan letterhead",
            pricing = Pricing.PerPiece(
                listOf(Slab(5, 150_00), Slab(20, 120_00), Slab(50, 95_00)), gramsPerPiece = 250.0
            ),
            options = listOf(
                OptionGroup("Copies", listOf(Choice("1 + 1 copy"), Choice("1 + 2 copies", 40))),
                OptionGroup("Size", listOf(Choice("A5"), Choice("A4", 70))),
            ),
            designFeePaise = 150_00,
        ),
    )

    fun find(id: String): Product? = products.find { it.id == id }

    /** Products that contain every word of [query]. "banner" also finds "banners", and the other way round. */
    fun search(query: String): List<Product> {
        val words = query.lowercase().split(" ").filter { it.isNotBlank() }.map { it.removeSuffix("s") }
        return products.filter { p ->
            val text = "${p.name} ${p.description} ${p.searchWords}".lowercase()
            words.all { it in text }
        }
    }
}

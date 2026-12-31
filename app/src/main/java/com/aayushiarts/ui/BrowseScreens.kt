package com.aayushiarts.ui

import com.aayushiarts.ui.theme.MutedOnGlass
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.aayushiarts.Click
import com.aayushiarts.Events
import com.aayushiarts.R
import com.aayushiarts.data.Catalog
import com.aayushiarts.data.Product
import com.aayushiarts.data.ShopInfo
import com.aayushiarts.ui.theme.Amber
import com.aayushiarts.ui.theme.AppType
import com.aayushiarts.ui.theme.Brand
import com.aayushiarts.ui.theme.Crimson
import com.aayushiarts.ui.theme.Fill
import com.aayushiarts.ui.theme.Ink
import com.aayushiarts.ui.theme.Line
import com.aayushiarts.ui.theme.Marigold
import com.aayushiarts.ui.theme.Mist
import com.aayushiarts.ui.theme.Muted
import com.aayushiarts.ui.theme.NightBlue
import com.aayushiarts.ui.theme.Surface
import com.aayushiarts.ui.theme.TextDark
import kotlinx.coroutines.delay

private const val SLIDE_MS = 4000L

@Composable
fun HomeScreen(
    loggedIn: Boolean,
    onProduct: (Product) -> Unit,
    onAllProducts: () -> Unit,
    onLogIn: () -> Unit,
    onHelp: () -> Unit,
    navBar: @Composable () -> Unit,
) = Page(gap = 20.dp, footer = true, bottom = navBar) {
    val visiting = Catalog.products[0]
    val marriage = Catalog.products[1]
    val flex = Catalog.products[2]
    val tshirt = Catalog.find("tshirt")!!

    Row(Modifier.enter(0), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        Image(painterResource(R.drawable.logo), null, Modifier.size(40.dp))
        Text(ShopInfo.NAME, Modifier.weight(1f).semantics { heading() }, style = AppType.title, color = Ink)
        if (loggedIn) SmallButton("Help", Click.HELP, onHelp, icon = R.drawable.ic_chat) else SmallButton("Log in", Click.LOG_IN, onLogIn)
    }
    HeroCarousel(
        listOf(
            Slide("Printed by us, delivered across India", "See products", R.drawable.art_pamphlet, Fill, Surface, Ink, onAllProducts),
            Slide("Marriage cards with foil and box styles", "View cards", R.drawable.art_marriage, Crimson, Surface, Crimson) { onProduct(marriage) },
            Slide("T-shirts and mugs with your own print", "Order T-shirts", R.drawable.art_tshirt, NightBlue, Surface, NightBlue) { onProduct(tshirt) },
            Slide("No design? We will make it for you", "Order now", R.drawable.art_visiting, Marigold, TextDark, Ink) { onProduct(visiting) },
        )
    )
    Column(Modifier.enter(2), Arrangement.spacedBy(12.dp)) {
        Text("What do you want to print?", Modifier.semantics { heading() }, style = AppType.heading)
        Box(
            Modifier.fillMaxWidth().tappable(RoundedCornerShape(24.dp), Amber) {
                Events.click(Click.HOME_PRODUCT, visiting.id)
                onProduct(visiting)
            }
                .heightIn(min = 176.dp),
        ) {
            Art(R.drawable.art_visiting, 190.dp, Modifier.align(Alignment.CenterEnd).padding(end = 8.dp))
            Column(Modifier.padding(20.dp).widthIn(max = 180.dp).heightIn(min = 136.dp), Arrangement.SpaceBetween) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(visiting.name, style = AppType.title)
                    Text("Matte, glossy or premium", Modifier.width(120.dp), style = AppType.small, color = Muted)
                }
                Text(
                    if (loggedIn) startingPrice(visiting) else "See options",
                    style = AppType.bodyStrong, color = Ink,
                )
            }
        }
        Row(Modifier.height(IntrinsicSize.Max), Arrangement.spacedBy(12.dp)) {
            for ((product, guestText) in listOf(marriage to "With envelope", flex to "Any size")) {
                val look = lookOf(product.id)
                SmallCard(
                    product.name, if (loggedIn) startingPrice(product) else guestText, look.tint,
                    onClick = { Events.click(Click.HOME_PRODUCT, product.id); onProduct(product) },
                ) { Art(look.art, 84.dp) }
            }
            SmallCard("More", "T-shirts, mugs, gifts", Surface, bordered = true, onClick = { Events.click(Click.MORE_PRODUCTS); onAllProducts() }) {
                Box(Modifier.size(84.dp, 63.dp), Alignment.Center) {
                    Box(Modifier.background(Mist, CircleShape).padding(14.dp)) { AppIcon(R.drawable.ic_grid) }
                }
            }
        }
    }
}

@Composable
private fun RowScope.SmallCard(
    title: String,
    details: String,
    background: Color,
    bordered: Boolean = false,
    onClick: () -> Unit,
    picture: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier.weight(1f).fillMaxHeight().tappable(shape, background, onClick = onClick)
            .then(if (bordered) Modifier.border(1.dp, Line, shape) else Modifier)
            .padding(8.dp, 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        picture()
        Text(title, Modifier.padding(top = 6.dp), style = AppType.smallStrong, textAlign = TextAlign.Center)
        Text(details, style = AppType.caption, color = Muted, textAlign = TextAlign.Center)
    }
}

private class Slide(
    val title: String,
    val action: String,
    val art: Int,
    val background: Color,
    val text: Color,
    val actionColor: Color,
    val onClick: () -> Unit,
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HeroCarousel(slides: List<Slide>) {
    val pager = rememberPagerState { slides.size }
    val dragged by pager.interactionSource.collectIsDraggedAsState()
    // Waits again after every slide change, and never moves under the customer's finger.
    LaunchedEffect(dragged, pager.settledPage) {
        if (!dragged) {
            delay(SLIDE_MS)
            pager.animateScrollToPage((pager.settledPage + 1) % slides.size)
        }
    }
    // Bigger text needs a taller slide.
    val height = 208.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
    Column(Modifier.enter(1), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
        HorizontalPager(pager, Modifier.clip(RoundedCornerShape(24.dp)), pageSpacing = 12.dp) { i ->
            val slide = slides[i]
            val open = { Events.click(Click.HOME_SLIDE, slide.action); slide.onClick() }
            Box(
                Modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(24.dp))
                    .background(slide.background).clickable(onClick = open),
            ) {
                Art(
                    slide.art, 160.dp,
                    Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = 12.dp).graphicsLayer {
                        // The picture moves a little further than the slide and turns into place.
                        val away = i - pager.currentPage - pager.currentPageOffsetFraction
                        translationX = away * 90.dp.toPx()
                        rotationZ = away * 14f
                    },
                )
                Column(Modifier.fillMaxSize().padding(20.dp), Arrangement.SpaceBetween) {
                    Text(slide.title, Modifier.widthIn(max = 210.dp), style = AppType.title, color = slide.text)
                    SmallButton(slide.action, Click.HOME_SLIDE, slide.onClick, Surface, slide.actionColor, item = slide.action)
                }
            }
        }
        Row(
            Modifier.semantics { contentDescription = "Slide ${pager.currentPage + 1} of ${slides.size}" },
            Arrangement.spacedBy(6.dp),
        ) {
            slides.indices.forEach { i ->
                val on = i == pager.currentPage
                val width by animateDpAsState(if (on) 22.dp else 8.dp, label = "dot")
                Box(Modifier.size(width, 8.dp).background(if (on) Brand else Line, CircleShape))
            }
        }
    }
}

@Composable
fun ProductsScreen(
    loggedIn: Boolean,
    onProduct: (Product) -> Unit,
    onLogIn: () -> Unit,
    onAsk: (String) -> Unit,
    navBar: @Composable () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    Page(gap = 12.dp, bottom = navBar, top = { SearchBar(query) { query = it } }) {
        Products(query, loggedIn, onProduct, onLogIn, onAsk) { query = "" }
    }
}

@Composable
private fun Products(
    query: String,
    loggedIn: Boolean,
    onProduct: (Product) -> Unit,
    onLogIn: () -> Unit,
    onAsk: (String) -> Unit,
    onClear: () -> Unit,
) {
    val results = Catalog.search(query)
    val searching = query.isNotBlank()
    Text(if (searching) "Search" else "All products", Modifier.semantics { heading() }, style = AppType.title)

    if (results.isEmpty()) {
        EmptyState(
            "Nothing found for “${query.trim()}”",
            "We may still be able to print it. Ask us on WhatsApp.",
        ) {
            BigButton("Ask on WhatsApp", Click.ASK_ON_WHATSAPP, { onAsk(query.trim()) }, kind = ButtonKind.WHATSAPP)
            BigButton("See all products", Click.SEE_ALL_PRODUCTS, onClear, kind = ButtonKind.SECONDARY)
        }
        return
    }
    if (searching) {
        Text(if (results.size == 1) "1 product" else "${results.size} products", style = AppType.small, color = Muted)
    } else if (!loggedIn) {
        Row(
            Modifier.fillMaxWidth().background(Mist, RoundedCornerShape(16.dp)).padding(16.dp, 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Log in to see prices and order", Modifier.weight(1f), style = AppType.smallStrong)
            SmallButton("Log in", Click.LOG_IN, onLogIn, Fill, Surface)
        }
    }
    results.forEachIndexed { i, product ->
        key(product.id) {
            ProductRow(
                lookOf(product.id), product.name, product.description,
                if (loggedIn) startingPrice(product) else null, Click.PRODUCT, product.id, Modifier.enter(i),
            ) { onProduct(product) }
        }
    }
}

/** Glass search bar that stays at the top. */
@Composable
private fun SearchBar(query: String, onChange: (String) -> Unit) {
    val corner = 28.dp
    OutlinedTextField(
        value = query,
        onValueChange = { onChange(it.take(60)) },
        modifier = Modifier.padding(start = GlassShape.Margin, end = GlassShape.Margin, top = 4.dp, bottom = 8.dp)
            .fillMaxWidth().glass(corner).semantics { contentDescription = "Search products" },
        placeholder = { Text("Search cards, T-shirts, mugs…", style = AppType.body, color = MutedOnGlass, maxLines = 1) },
        leadingIcon = { AppIcon(R.drawable.ic_search, MutedOnGlass, 22.dp) },
        trailingIcon = if (query.isEmpty()) null else {
            { IconButton({ Events.click(Click.CLEAR_SEARCH); onChange("") }) { AppIcon(R.drawable.ic_close, MutedOnGlass, 20.dp, "Clear search") } }
        },
        singleLine = true,
        textStyle = AppType.body,
        shape = RoundedCornerShape(corner),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
            unfocusedBorderColor = Color.Transparent,
        ),
    )
}

@Composable
fun EmptyState(title: String, details: String, actions: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(top = 60.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Art(R.drawable.art_pamphlet, 180.dp)
        Text(title, style = AppType.title, textAlign = TextAlign.Center)
        Text(details, Modifier.padding(bottom = 6.dp), style = AppType.body, color = Muted, textAlign = TextAlign.Center)
        actions()
    }
}

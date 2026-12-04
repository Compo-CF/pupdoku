package com.compofelice.pupdoku.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.compofelice.pupdoku.model.EventPasses
import com.compofelice.pupdoku.store.ProductId
import kotlinx.coroutines.launch

const val PRIVACY_URL = "https://afterhoursdevstudio.com/pupdoku/privacy/"
const val PLAY_TERMS_URL = "https://play.google.com/about/play-terms/"
const val MANAGE_SUBS_URL = "https://play.google.com/store/account/subscriptions?sku=paradepass_monthly&package=com.compofelice.pupdoku"

@Composable
fun ShopScreen() {
    val app = LocalApp.current
    val nav = LocalNav.current
    val store = app.store
    val st = store.state
    val billing = app.billing
    val scope = rememberCoroutineScope()

    fun price(id: ProductId) = billing?.price(id) ?: id.fallbackPrice
    fun buy(id: ProductId) {
        val b = billing ?: return
        if (b.purchaseInFlight) return
        scope.launch { if (b.purchase(app.activity, id)) { app.sound.play("unlock"); app.haptics.unlock() } }
    }
    fun open(url: String) = runCatching { app.activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }

    SheetScreen("Shop", onClose = { nav.pop() }, spacing = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Chip("🦴 ${st.bones} Bones"); HSpace(8.dp)
            Chip("💡 ${if (st.hasParadePass) "∞" else st.hintBalance} hints")
        }
        billing?.message?.let { msg ->
            PupCard(Modifier.fillMaxWidth(), padding = 12.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(msg, style = pup(14), modifier = Modifier.weight(1f))
                    TextButton(onClick = { billing.message = null }) { Text("OK", style = pup(14, FontWeight.Bold, Palette.accentDeep)) }
                }
            }
        }
        if (billing?.didTip == true) Text("Thank you so much! 🐶💛", style = pup(16, FontWeight.Bold, Palette.success))

        // Parade Pass
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Gradients.parade).padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("🎉 Parade Pass", style = pup(22, FontWeight.Bold, Color.White))
            listOf("Unlimited hints", "No ads, ever", "Every puzzle, every size").forEach {
                Text("✓ $it", style = pup(15, FontWeight.Medium, Color.White))
            }
            if (st.hasParadePass) {
                Text("You’re in the parade! Thank you.", style = pup(16, FontWeight.Bold, Color.White))
                TextButton(onClick = { open(MANAGE_SUBS_URL) }) { Text("Manage subscription", style = pup(14, FontWeight.SemiBold, Color.White)) }
            } else {
                PupButton({ buy(ProductId.PARADE_PASS) }, Modifier.fillMaxWidth().height(56.dp), face = SolidColor(Color.White), base = Palette.paradeInk, radius = 18.dp) {
                    Text("Join for ${price(ProductId.PARADE_PASS)} / month", style = pup(18, FontWeight.Bold, Palette.paradeInk), modifier = Modifier.align(Alignment.Center))
                }
                Text(
                    "Renews automatically every month until cancelled. Cancel anytime in Google Play > Payments & subscriptions, at least 24 hours before renewal.",
                    style = pup(12, FontWeight.Medium, Color.White.copy(alpha = 0.9f)),
                )
                Row {
                    TextButton(onClick = { open(PLAY_TERMS_URL) }) { Text("Terms", style = pup(13, FontWeight.SemiBold, Color.White)) }
                    TextButton(onClick = { open(PRIVACY_URL) }) { Text("Privacy", style = pup(13, FontWeight.SemiBold, Color.White)) }
                }
            }
        }

        if (!st.starterPackApplied) {
            ShopRow("🎁", "Starter Pack", "600 Bones + Remove Ads + Midnight theme", price(ProductId.STARTER_PACK)) { buy(ProductId.STARTER_PACK) }
        }

        SectionTitle("Bones")
        ProductId.bonePacks.forEach { p -> ShopRow("🦴", p.title, "Spend on themes, passes and hints", price(p)) { buy(p) } }

        ShopExtras(price = ::price, buy = ::buy)
    }
}

@Composable
private fun ShopExtras(price: (ProductId) -> String, buy: (ProductId) -> Unit) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val store = app.store
    val st = store.state
    val scope = rememberCoroutineScope()

    SectionTitle("Event Passes")
    EventPasses.all.forEach { p ->
        val pid = ProductId.fromId(p.productId) ?: return@forEach
        if (p.id in st.ownedEventPasses) {
            ShopRow(p.emoji, p.name, "Owned · theme + costume unlocked", "✓", enabled = false) {}
        } else {
            ShopRow(p.emoji, p.name, "Seasonal theme + puppy costume", price(pid)) { buy(pid) }
            val canBones = st.bones >= p.bonesPrice
            ShopRow("🦴", "…or ${p.bonesPrice} Bones", if (canBones) "Use your Bones" else "Earn Bones by solving boards", "${p.bonesPrice}", enabled = canBones) {
                if (store.buyEventPassWithBones(p)) { app.sound.play("unlock"); app.haptics.unlock() }
            }
        }
    }
    ShopRow("🎨", "Board Themes", "Spend Bones on new colours", "›") { nav.push(Screen.THEMES) }

    SectionTitle("Hints")
    ProductId.hintPacks.forEach { p -> ShopRow("💡", p.title, "Hints never expire", price(p)) { buy(p) } }

    if (!st.adFree) {
        SectionTitle("No ads")
        ShopRow("🚫", "Remove Ads", "No banners or between-puzzle ads", price(ProductId.REMOVE_ADS)) { buy(ProductId.REMOVE_ADS) }
    }

    SectionTitle("Tip the developer")
    Text("Pupdoku is made by one person. Tips keep new puzzles coming.", style = pup(13, FontWeight.Medium, Palette.inkSoft))
    ProductId.tips.forEach { p -> ShopRow("💛", p.title, "Thank you!", price(p)) { buy(p) } }

    TextButton(onClick = { scope.launch { app.billing?.restore() } }, modifier = Modifier.fillMaxWidth()) {
        Text("Restore purchases", style = pup(15, FontWeight.SemiBold, Palette.accentDeep))
    }
}

@Composable
fun ShopRow(icon: String, title: String, subtitle: String, price: String, enabled: Boolean = true, onClick: () -> Unit) {
    PupButton(onClick, Modifier.fillMaxWidth().height(70.dp), radius = 18.dp, enabled = enabled) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp).align(Alignment.Center), verticalAlignment = Alignment.CenterVertically) {
            Text(icon, style = pup(26)); HSpace(12.dp)
            Column(Modifier.weight(1f)) {
                Text(title, style = pup(16, FontWeight.Bold))
                Text(subtitle, style = pup(12, FontWeight.Medium, Palette.inkSoft))
            }
            Text(
                price,
                style = pup(15, FontWeight.Bold, if (enabled) Color.White else Palette.inkSoft),
                modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(if (enabled) Palette.accentDeep else Palette.line).padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
}

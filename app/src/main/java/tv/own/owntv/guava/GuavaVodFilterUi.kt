package tv.own.owntv.guava

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.tv.material3.Text
import tv.own.owntv.R
import tv.own.owntv.ui.components.OwnTVIcon
import tv.own.owntv.ui.stage.StagePill
import tv.own.owntv.ui.stage.StageRow
import tv.own.owntv.ui.stage.StageTool
import tv.own.owntv.ui.stage.stageGlass
import tv.own.owntv.ui.theme.StageColors
import tv.own.owntv.ui.theme.mpx
import tv.own.owntv.ui.theme.stageAccent
import tv.own.owntv.ui.theme.stageText

/**
 * Guavaplayer (mockup 17A): the languages of Films / Séries, as pills in the tool row — "All", then each
 * language the category names carry (French first). OK ticks or unticks; several can be ticked.
 */
@Composable
fun GuavaLangPills(
    options: List<GuavaVodFilter.LangOption>,
    ticked: Set<String>,
    onToggle: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (options.isEmpty()) return
    LazyRow(
        modifier.focusGroup(),
        horizontalArrangement = Arrangement.spacedBy(10.mpx),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        item(key = "all") {
            StagePill(
                text = stringResource(R.string.guava_lang_all),
                onClick = { onToggle(null) },
                icon = if (ticked.isEmpty()) OwnTVIcon.CHECK else null,
                highlighted = ticked.isEmpty(),
                dimmed = ticked.isNotEmpty(),
            )
        }
        items(options, key = { it.code }) { o ->
            val on = o.code in ticked
            StagePill(
                text = o.code,
                onClick = { onToggle(o.code) },
                icon = if (on) OwnTVIcon.CHECK else null,
                highlighted = on,
                dimmed = !on,
            )
        }
    }
}

/** "Genres : 6 sur 7 ▾" in the tool row, beside the sort (mockup 17A). */
@Composable
fun GuavaGenresTool(genres: List<GuavaVodFilter.GenreOption>, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val off = genres.count { !it.on }
    StageTool(
        text = if (off == 0) stringResource(R.string.guava_genres_title)
        else stringResource(R.string.guava_genres_count, genres.size - off, genres.size),
        onClick = onClick,
        icon = OwnTVIcon.LIST,
        valueAccent = off > 0,
        modifier = modifier,
    )
}

/**
 * The genres panel on the right (mockup 17B): the ticked languages' categories merged by genre, a box
 * to tick on each, "Tick all" / "Untick all", "Pick a single category…" and the count. Back closes.
 */
@Composable
fun GuavaGenresPanel(
    langs: Set<String>,
    genres: List<GuavaVodFilter.GenreOption>,
    countText: String,
    width: Dp,
    onGenre: (String, Boolean) -> Unit,
    onAll: (Boolean) -> Unit,
    onOneCategory: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onDismiss)
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }
    val title = if (langs.isEmpty()) stringResource(R.string.guava_genres_title)
    else stringResource(R.string.guava_genres_title_langs, langs.sorted().joinToString(" + "))
    Box(modifier.fillMaxHeight().width(width).padding(top = 24.mpx, bottom = 24.mpx, end = 24.mpx)) {
        Column(
            Modifier.fillMaxHeight().fillMaxWidth().stageGlass(28.mpx, overContent = true)
                .padding(start = 18.mpx, end = 18.mpx, top = 24.mpx, bottom = 18.mpx)
                .focusGroup(),
        ) {
            Text(title, style = stageText(26, 800), color = StageColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 10.mpx, bottom = 12.mpx))
            Row(Modifier.padding(start = 4.mpx, bottom = 10.mpx), horizontalArrangement = Arrangement.spacedBy(10.mpx)) {
                StagePill(text = stringResource(R.string.guava_genres_all_on), onClick = { onAll(true) }, modifier = Modifier.focusRequester(first))
                StagePill(text = stringResource(R.string.guava_genres_all_off), onClick = { onAll(false) })
            }
            LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                if (genres.isEmpty()) item(key = "empty") {
                    Text(stringResource(R.string.guava_genres_empty), style = stageText(18, 500), color = StageColors.Muted,
                        maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(14.mpx))
                }
                items(genres, key = { it.key }) { g ->
                    StageRow(onClick = { onGenre(g.key, !g.on) }, height = 64.mpx, horizontalPadding = 14.mpx, gap = 14.mpx) { focused ->
                        GuavaTickBox(g.on)
                        Text(
                            guavaGenreName(g), style = stageText(20, 700),
                            color = if (focused) StageColors.FxText else if (g.on) StageColors.Text else StageColors.Dim,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                        )
                        val tags = g.langs.joinToString(" · ")
                        if (tags.isNotEmpty() && langs.size != 1) {
                            Text(tags, style = stageText(14, 700), color = StageColors.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text(tv.own.owntv.ui.format.localizedInteger(g.count), style = stageText(16, 600), color = StageColors.Muted, maxLines = 1, overflow = TextOverflow.Clip)
                    }
                }
                item(key = "one-category") {
                    StageRow(onClick = onOneCategory, height = 60.mpx, horizontalPadding = 14.mpx, gap = 14.mpx) { focused ->
                        OwnTVIcon(OwnTVIcon.LIST, if (focused) StageColors.FxText else StageColors.Muted, Modifier.size(22.mpx))
                        Text(stringResource(R.string.guava_genres_one_category), style = stageText(18, 600),
                            color = if (focused) StageColors.FxText else StageColors.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            Spacer(Modifier.height(10.mpx))
            StagePill(text = stringResource(R.string.guava_genres_show, countText), onClick = onDismiss, icon = OwnTVIcon.PLAY_CIRCLE, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun GuavaTickBox(on: Boolean) {
    val accent = stageAccent
    val shape = RoundedCornerShape(7.mpx)
    Box(
        Modifier.size(28.mpx).then(
            if (on) Modifier.background(accent.accent, shape) else Modifier.border(2.mpx, StageColors.Dim, shape),
        ),
        contentAlignment = Alignment.Center,
    ) {
        if (on) OwnTVIcon(OwnTVIcon.CHECK, accent.onAccent, Modifier.size(20.mpx))
        else Spacer(Modifier.size(1.mpx).background(Color.Transparent))
    }
}

/** The name of a genre: translated for the ones the table knows, the provider's own words otherwise. */
@Composable
internal fun guavaGenreName(g: GuavaVodFilter.GenreOption): String = when (g.key) {
    "general" -> stringResource(R.string.guava_genre_general)
    "football" -> stringResource(R.string.guava_genre_football)
    "basketball" -> stringResource(R.string.guava_genre_basketball)
    "hockey" -> stringResource(R.string.guava_genre_hockey)
    "baseball" -> stringResource(R.string.guava_genre_baseball)
    "rugby" -> stringResource(R.string.guava_genre_rugby)
    "americanfootball" -> stringResource(R.string.guava_genre_americanfootball)
    "fight" -> stringResource(R.string.guava_genre_fight)
    "motorsport" -> stringResource(R.string.guava_genre_motorsport)
    "golf" -> stringResource(R.string.guava_genre_golf)
    "cycling" -> stringResource(R.string.guava_genre_cycling)
    "handball" -> stringResource(R.string.guava_genre_handball)
    "tennis" -> stringResource(R.string.guava_genre_tennis)
    "afl" -> stringResource(R.string.guava_genre_afl)
    "classics" -> stringResource(R.string.guava_genre_classics)
    "martial" -> stringResource(R.string.guava_genre_martial)
    "top" -> stringResource(R.string.guava_genre_top)
    "saga" -> stringResource(R.string.guava_genre_saga)
    "ad" -> stringResource(R.string.guava_genre_ad)
    "hbo" -> stringResource(R.string.guava_genre_hbo)
    "paramount" -> stringResource(R.string.guava_genre_paramount)
    "discovery" -> stringResource(R.string.guava_genre_discovery)
    "marvel" -> stringResource(R.string.guava_genre_marvel)
    "showtime" -> stringResource(R.string.guava_genre_showtime)
    "starwars" -> stringResource(R.string.guava_genre_starwars)
    "asia" -> stringResource(R.string.guava_genre_asia)
    "reality" -> stringResource(R.string.guava_genre_reality)
    "kids" -> stringResource(R.string.guava_genre_kids)
    "animation" -> stringResource(R.string.guava_genre_animation)
    "action" -> stringResource(R.string.guava_genre_action)
    "adventure" -> stringResource(R.string.guava_genre_adventure)
    "comedy" -> stringResource(R.string.guava_genre_comedy)
    "drama" -> stringResource(R.string.guava_genre_drama)
    "horror" -> stringResource(R.string.guava_genre_horror)
    "thriller" -> stringResource(R.string.guava_genre_thriller)
    "scifi" -> stringResource(R.string.guava_genre_scifi)
    "western" -> stringResource(R.string.guava_genre_western)
    "documentary" -> stringResource(R.string.guava_genre_documentary)
    "romance" -> stringResource(R.string.guava_genre_romance)
    "fantasy" -> stringResource(R.string.guava_genre_fantasy)
    "war" -> stringResource(R.string.guava_genre_war)
    "crime" -> stringResource(R.string.guava_genre_crime)
    "music" -> stringResource(R.string.guava_genre_music)
    "sport" -> stringResource(R.string.guava_genre_sport)
    "christmas" -> stringResource(R.string.guava_genre_christmas)
    "history" -> stringResource(R.string.guava_genre_history)
    "biography" -> stringResource(R.string.guava_genre_biography)
    "family" -> stringResource(R.string.guava_genre_family)
    "mystery" -> stringResource(R.string.guava_genre_mystery)
    "new" -> stringResource(R.string.guava_genre_new)
    "4k" -> stringResource(R.string.guava_genre_4k)
    "netflix" -> stringResource(R.string.guava_genre_netflix)
    "disney" -> stringResource(R.string.guava_genre_disney)
    "prime" -> stringResource(R.string.guava_genre_prime)
    "apple" -> stringResource(R.string.guava_genre_apple)
    "standup" -> stringResource(R.string.guava_genre_standup)
    else -> g.label
}

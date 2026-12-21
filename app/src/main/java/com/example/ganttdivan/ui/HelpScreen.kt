package com.example.ganttdivan.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Une rubrique du guide : un titre et des points. */
private class HelpSection(val title: String, val points: List<String>)

private val GUIDE = listOf(
    HelpSection(
        "À quoi sert l'app",
        listOf(
            "Elle affiche vos projets Todoist sous forme de diagramme de Gantt : une ligne par projet, section et tâche, une barre par période.",
            "Vous pouvez replanifier une tâche en déplaçant ou en étirant sa barre ; la modification est envoyée à Todoist.",
        ),
    ),
    HelpSection(
        "Premier lancement",
        listOf(
            "Dans Todoist (web ou app) : Paramètres › Intégrations › onglet Développeur › copiez le « Token API ».",
            "Dans l'app : Réglages › collez le token › Tester › Enregistrer.",
            "Le token est chiffré sur l'appareil et n'est envoyé qu'à Todoist.",
        ),
    ),
    HelpSection(
        "Se déplacer dans le Gantt",
        listOf(
            "Glisser : faire défiler dans le temps et entre les lignes.",
            "Pincer : zoomer (du jour au mois).",
            "Boutons Jour / Semaine / Mois : changer l'échelle ; « Aujourd'hui » recentre sur la date du jour.",
            "Toucher un projet ou une section dans la colonne de gauche : le replier ou le déplier.",
            "Souris / Chromebook : molette = horizontal, Maj + molette = vertical, Ctrl + molette = zoom.",
        ),
    ),
    HelpSection(
        "Modifier une tâche",
        listOf(
            "Appui long sur une barre puis glisser : déplacer la tâche (début et fin ensemble).",
            "Appui long sur une extrémité puis glisser : changer seulement le début ou la fin.",
            "Toucher une barre ou un nom : voir les détails (projet, dates, durée) et « Ouvrir dans Todoist ».",
            "En cas d'erreur réseau, la barre revient à sa place et un message s'affiche.",
        ),
    ),
    HelpSection(
        "D'où viennent les dates",
        listOf(
            "Début : la balise [start=AAAA-MM-JJ] écrite dans la description de la tâche, sinon sa date d'échéance.",
            "Fin : la « deadline » de la tâche, sinon sa date d'échéance.",
            "Une tâche avec une seule date dure un jour.",
            "Quand vous déplacez une barre, l'app met à jour la balise [start=…] (sans toucher au reste de la description) et la deadline.",
        ),
    ),
    HelpSection(
        "Barres particulières",
        listOf(
            "Section et projet : barre fine hachurée qui couvre toutes leurs tâches. Elle se calcule toute seule et ne se déplace pas.",
            "Tâche récurrente (↻, atténuée) : seule la prochaine occurrence est affichée ; elle n'est pas modifiable ici.",
            "Tâches sans aucune date : dans la liste « Non planifié » en bas de l'écran (toucher pour la déplier).",
        ),
    ),
    HelpSection(
        "Réglages",
        listOf(
            "Vue par défaut : l'échelle affichée à l'ouverture.",
            "Projets affichés : cochez les projets à montrer dans le Gantt.",
            "Synchronisation : automatique toutes les 30 minutes ; le bouton ⟳ en haut ou « Actualiser maintenant » la lance tout de suite.",
            "Sans réseau, les dernières données restent affichées.",
        ),
    ),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelpScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Guide d'utilisation") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Retour") }
                },
            )
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                GUIDE.forEachIndexed { i, section ->
                    if (i > 0) HorizontalDivider()
                    Text(section.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    section.points.forEach { HelpPoint(it) }
                }
            }
        }
    }
}

@Composable
private fun HelpPoint(text: String) {
    Row {
        Text("•", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.width(18.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

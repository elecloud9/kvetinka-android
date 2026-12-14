package app.kvetinka.sharing

import android.content.Context
import app.kvetinka.data.CookStage
import app.kvetinka.data.Ingredient
import app.kvetinka.data.Note
import app.kvetinka.data.NoteKind
import app.kvetinka.data.Repository
import app.kvetinka.data.SaveKind
import app.kvetinka.data.SavedItem
import app.kvetinka.data.Step
import java.io.File

/** Adds a recipe received as a `.kvetinka` file to the Inbox. */
class RecipeImporter(private val context: Context, private val repo: Repository) {

    suspend fun import(pkg: RecipePackage): Long {
        val categoryId = pkg.category?.let { repo.categories.byName(it)?.id }
        val id = repo.saves.insert(
            SavedItem(
                kind = SaveKind.RECIPE,
                title = pkg.title,
                sourceUrl = pkg.sourceUrl,
                sourceName = pkg.sourceName,
                // The original author stays; who sent it is kept separately.
                author = pkg.author,
                publishedAt = pkg.publishedAt,
                sharedBy = pkg.sharedBy ?: "family",
                servings = pkg.servings,
                categoryId = categoryId,
                nutritionEnabled = listOf(pkg.caloriesKcal?.toDouble(), pkg.proteinGrams, pkg.carbsGrams, pkg.fatGrams, pkg.sugarGrams).any { it != null } || pkg.sugarFree,
                caloriesKcal = pkg.caloriesKcal,
                proteinGrams = pkg.proteinGrams,
                carbsGrams = pkg.carbsGrams,
                fatGrams = pkg.fatGrams,
                sugarGrams = pkg.sugarGrams,
                sugarFree = pkg.sugarFree,
            )
        )
        repo.saves.insertIngredients(pkg.ingredients.mapIndexed { i, l ->
            Ingredient(saveId = id, position = i, originalText = l.original, tweakText = l.tweak)
        })
        repo.saves.insertSteps(pkg.steps.mapIndexed { i, s ->
            Step(saveId = id, position = i, stage = CookStage.valueOf(s.stage), title = s.title,
                originalText = s.original, tweakText = s.tweak, timerSeconds = s.timerSeconds)
        })
        val dir = File(context.filesDir, "photos").apply { mkdirs() }
        pkg.photos.forEachIndexed { i, bytes ->
            val name = "photos/shared-$id-${i + 1}.jpg"
            File(context.filesDir, name).writeBytes(bytes)
            repo.saves.insertNote(Note(saveId = id, kind = NoteKind.PHOTO, filePath = name))
        }
        check(dir.exists())
        return id
    }
}

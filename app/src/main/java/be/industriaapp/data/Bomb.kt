package be.industriaapp.data

import be.industriaapp.t
import kotlin.random.Random

/** The ticking bomb: name something from the category and pass the phone on before it goes off. Bomb.swift has the same categories. */
object Bomb {
    /** How long the bomb ticks, in milliseconds. Nobody may know. */
    fun fuse(random: Random = Random.Default) = random.nextLong(15_000, 50_001)

    /** The pause until the next tick. It gets shorter, but never gives away the exact end. */
    fun pause(passed: Long) = (1000 - passed / 60).coerceIn(280, 1000)

    fun category(used: Set<String>, random: Random = Random.Default) = categories.filter { it !in used }.ifEmpty { categories }.random(random)

    val categories get() = listOf(
        t("Cafés in Leuven", "Cafés in Leuven", "Cafés à Louvain"), t("Streets and squares in Leuven", "Straten en pleinen in Leuven", "Rues et places de Louvain"),
        t("Things you find in a student room", "Dingen op een kot", "Choses dans un kot"), t("Dishes at Alma", "Gerechten in de Alma", "Plats de l'Alma"),
        t("Courses at Groep T", "Vakken op Groep T", "Cours à Groep T"), t("Excuses for being late to class", "Excuses om te laat te komen in de les", "Excuses pour arriver en retard au cours"),
        t("Student associations", "Studentenkringen", "Cercles étudiants"), t("Songs for a cantus", "Cantusliederen", "Chansons de cantus"),
        t("Units in physics", "Eenheden uit de fysica", "Unités de physique"), t("Chemical elements", "Chemische elementen", "Éléments chimiques"),
        t("Tools", "Gereedschap", "Outils"), t("Programming languages", "Programmeertalen", "Langages de programmation"),
        t("Famous scientists", "Bekende wetenschappers", "Scientifiques célèbres"), t("Things with a battery", "Dingen met een batterij", "Choses avec une batterie"),
        t("Things that can break in a lab", "Dingen die stuk kunnen in een labo", "Choses qui cassent dans un labo"), t("Belgian beers", "Belgische bieren", "Bières belges"),
        t("Belgian cities", "Belgische steden", "Villes belges"), t("Famous Belgians", "Bekende Belgen", "Belges célèbres"),
        t("Sauces for chips", "Sauzen bij de frieten", "Sauces pour les frites"), t("Toppings for a pizza", "Dingen op een pizza", "Garnitures de pizza"),
        t("Sweets", "Snoep", "Bonbons"), t("Fruit", "Fruit", "Fruits"), t("Vegetables", "Groenten", "Légumes"), t("Things in a fridge", "Dingen in een koelkast", "Choses dans un frigo"),
        t("Animals with four legs", "Dieren met vier poten", "Animaux à quatre pattes"), t("Animals in the sea", "Dieren in de zee", "Animaux de la mer"),
        t("Countries in Europe", "Landen in Europa", "Pays d'Europe"), t("Capital cities", "Hoofdsteden", "Capitales"),
        t("Sports with a ball", "Sporten met een bal", "Sports avec un ballon"), t("Musical instruments", "Muziekinstrumenten", "Instruments de musique"),
        t("Films with a sequel", "Films met een vervolg", "Films avec une suite"), t("Series", "Series", "Séries"), t("Disney characters", "Disneyfiguren", "Personnages Disney"),
        t("Singers", "Zangers en zangeressen", "Chanteurs et chanteuses"), t("Car brands", "Automerken", "Marques de voiture"),
        t("Apps on your phone", "Apps op je gsm", "Applis sur ton téléphone"), t("Things you take on a ski trip", "Dingen die je meeneemt op skireis", "Choses à prendre au ski"),
        t("Things you do in the shower", "Dingen die je doet onder de douche", "Choses qu'on fait sous la douche"), t("Things that smell bad", "Dingen die stinken", "Choses qui sentent mauvais"),
        t("Reasons to stay in bed", "Redenen om in bed te blijven", "Raisons de rester au lit"),
    )
}

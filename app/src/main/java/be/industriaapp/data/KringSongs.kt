package be.industriaapp.data

/**
 * The songs of the student associations in Leuven. Their writers still hold the rights, so the app
 * opens the page with the text instead of shipping it.
 */
class KringSong(val kring: String, val url: String)

/** Industria first, then by name. */
val kringSongs = listOf(
    KringSong("Industria", "https://www.academia-studentica.eu/wiki/nl/index.php/Industria#Lied"),
    KringSong("Alfa", "https://www.academia-studentica.eu/wiki/nl/index.php/Alfa#Lied"),
    KringSong("Apolloon", "https://www.academia-studentica.eu/wiki/nl/index.php/Apolloon#Lied"),
    KringSong("Atlas", "https://www.atlasleuven.be/kringlied/"),
    KringSong("Babylon", "https://www.academia-studentica.eu/wiki/nl/index.php/Babylon#Lied"),
    KringSong("Bios", "https://www.academia-studentica.eu/wiki/nl/index.php/Bios#Lied"),
    KringSong("Chemika", "https://www.academia-studentica.eu/wiki/nl/index.php/Chemika#Lied"),
    KringSong("Crimen", "https://www.academia-studentica.eu/wiki/nl/index.php/Crimen#Lied"),
    KringSong("Diana", "https://www.academia-studentica.eu/wiki/nl/index.php/Diana#Lied"),
    KringSong("Docentica", "https://www.academia-studentica.eu/wiki/nl/index.php/Docentica#Lied"),
    KringSong("Ekonomika", "https://www.academia-studentica.eu/wiki/nl/index.php/Ekonomika#Lied"),
    KringSong("Eoos", "https://www.academia-studentica.eu/wiki/nl/index.php/Eoos#Lied"),
    KringSong("Farmaceutica", "https://www.academia-studentica.eu/wiki/nl/index.php/Farmaceutica#Lied"),
    KringSong("Geos", "https://www.academia-studentica.eu/wiki/nl/index.php/Geos#Lied"),
    KringSong("Germania", "https://www.academia-studentica.eu/wiki/nl/index.php/Germania_(Leuven)#Lied"),
    KringSong("Historia", "https://www.academia-studentica.eu/wiki/nl/index.php/Historia#Lied"),
    KringSong("Katechetika", "https://www.academia-studentica.eu/wiki/nl/index.php/Katechetika#Lied"),
    KringSong("KLA", "https://www.klaleuven.be/kringlied/"),
    KringSong("LBK", "https://www.academia-studentica.eu/wiki/nl/index.php/Leuvense_Bio-ingenieurs_Kring_(LBK)#Lied"),
    KringSong("Mecenas", "https://www.academia-studentica.eu/wiki/nl/index.php/Mecenas#Lied"),
    KringSong("Medica", "https://www.academia-studentica.eu/wiki/nl/index.php/Medica#Lied"),
    KringSong("Merkator", "https://www.academia-studentica.eu/wiki/nl/index.php/Merkator#Lied"),
    KringSong("NFK", "https://www.academia-studentica.eu/wiki/nl/index.php/Nieuwe_Filosofische_Kring_(NFK)#Lied"),
    KringSong("Pedagogische Kring", "https://www.academia-studentica.eu/wiki/nl/index.php/Pedagogische_Kring#Lied"),
    KringSong("Politika", "https://www.academia-studentica.eu/wiki/nl/index.php/Politika#Lied"),
    KringSong("Psychologische Kring", "https://www.academia-studentica.eu/wiki/nl/index.php/Psychologische_Kring#Lied"),
    KringSong("VRG", "https://www.academia-studentica.eu/wiki/nl/index.php/Koninklijk_Vlaams_Rechtsgenootschap_(VRG)_-_Leuven#Lied"),
    KringSong("VTK", "https://www.academia-studentica.eu/wiki/nl/index.php/Vlaamse_Technische_Kring_(VTK)_-_Leuven#Lied"),
    KringSong("Wina", "https://www.academia-studentica.eu/wiki/nl/index.php/Wina#Lied"),
)

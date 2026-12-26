/// The songs of the student associations in Leuven. Their writers still hold the rights, so the app
/// opens the page with the text instead of shipping it.
struct KringSong {
    let kring: String
    let url: String
    var title: String { t("Song of \(kring)", "Kringlied \(kring)", "Chanson de \(kring)") }

    /// Industria first, then by name.
    static let all = [
        KringSong(kring: "Industria", url: "https://www.academia-studentica.eu/wiki/nl/index.php/Industria#Lied"),
        KringSong(kring: "Alfa", url: "https://www.academia-studentica.eu/wiki/nl/index.php/Alfa#Lied"),
        KringSong(kring: "Apolloon", url: "https://www.academia-studentica.eu/wiki/nl/index.php/Apolloon#Lied"),
        KringSong(kring: "Atlas", url: "https://www.atlasleuven.be/kringlied/"),
        KringSong(kring: "Babylon", url: "https://www.academia-studentica.eu/wiki/nl/index.php/Babylon#Lied"),
        KringSong(kring: "Bios", url: "https://www.academia-studentica.eu/wiki/nl/index.php/Bios#Lied"),
        KringSong(kring: "Chemika", url: "https://www.academia-studentica.eu/wiki/nl/index.php/Chemika#Lied"),
        KringSong(kring: "Crimen", url: "https://www.academia-studentica.eu/wiki/nl/index.php/Crimen#Lied"),
        KringSong(kring: "Diana", url: "https://www.academia-studentica.eu/wiki/nl/index.php/Diana#Lied"),
        KringSong(kring: "Docentica", url: "https://www.academia-studentica.eu/wiki/nl/index.php/Docentica#Lied"),
        KringSong(kring: "Ekonomika", url: "https://www.academia-studentica.eu/wiki/nl/index.php/Ekonomika#Lied"),
        KringSong(kring: "Eoos", url: "https://www.academia-studentica.eu/wiki/nl/index.php/Eoos#Lied"),
        KringSong(kring: "Farmaceutica", url: "https://www.academia-studentica.eu/wiki/nl/index.php/Farmaceutica#Lied"),
        KringSong(kring: "Geos", url: "https://www.academia-studentica.eu/wiki/nl/index.php/Geos#Lied"),
        KringSong(kring: "Germania", url: "https://www.academia-studentica.eu/wiki/nl/index.php/Germania_(Leuven)#Lied"),
        KringSong(kring: "Historia", url: "https://www.academia-studentica.eu/wiki/nl/index.php/Historia#Lied"),
        KringSong(kring: "Katechetika", url: "https://www.academia-studentica.eu/wiki/nl/index.php/Katechetika#Lied"),
        KringSong(kring: "KLA", url: "https://www.klaleuven.be/kringlied/"),
        KringSong(kring: "LBK", url: "https://www.academia-studentica.eu/wiki/nl/index.php/Leuvense_Bio-ingenieurs_Kring_(LBK)#Lied"),
        KringSong(kring: "Mecenas", url: "https://www.academia-studentica.eu/wiki/nl/index.php/Mecenas#Lied"),
        KringSong(kring: "Medica", url: "https://www.academia-studentica.eu/wiki/nl/index.php/Medica#Lied"),
        KringSong(kring: "Merkator", url: "https://www.academia-studentica.eu/wiki/nl/index.php/Merkator#Lied"),
        KringSong(kring: "NFK", url: "https://www.academia-studentica.eu/wiki/nl/index.php/Nieuwe_Filosofische_Kring_(NFK)#Lied"),
        KringSong(kring: "Pedagogische Kring", url: "https://www.academia-studentica.eu/wiki/nl/index.php/Pedagogische_Kring#Lied"),
        KringSong(kring: "Politika", url: "https://www.academia-studentica.eu/wiki/nl/index.php/Politika#Lied"),
        KringSong(kring: "Psychologische Kring", url: "https://www.academia-studentica.eu/wiki/nl/index.php/Psychologische_Kring#Lied"),
        KringSong(kring: "VRG", url: "https://www.academia-studentica.eu/wiki/nl/index.php/Koninklijk_Vlaams_Rechtsgenootschap_(VRG)_-_Leuven#Lied"),
        KringSong(kring: "VTK", url: "https://www.academia-studentica.eu/wiki/nl/index.php/Vlaamse_Technische_Kring_(VTK)_-_Leuven#Lied"),
        KringSong(kring: "Wina", url: "https://www.academia-studentica.eu/wiki/nl/index.php/Wina#Lied"),
    ]
}

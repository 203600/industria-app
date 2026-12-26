import SwiftUI

/// A tile that opens `page` of industria.be inside the app, or `url` when there is no such page.
private struct Topic: Identifiable {
    let title: String
    let text: String
    let icon: String
    let color: Int
    var page: String?
    var url: String?
    var id: String { title }
}

private let blue = 0x2747A8, red = 0xB4233C, teal = 0x0F766E, purple = 0x7C3AED, pink = 0xBE185D, green = 0x15803D, navy = 0x092059

/// Not a page of industria.be but the app's own screen, which links to that page.
let recupPage = "@recup"
private let recupPricesPage = "@recup-prices"
let magazinePage = "@magazine"
let songsPage = "@songs"
let shiftsPage = "@shifts"
let rewardsPage = "@rewards"
private let adminPage = "@admin"
/// Before the title of a song.
let songPage = "@song "
/// Before the address of a photo album.
let albumPage = "@album "

/// AssociationScreen.kt has the same tiles.
private var sections: [(String, [Topic])] { [
    (t("Study", "Studie", "Études"), [
        Topic(title: t("Course books", "Cursussen", "Syllabus"), text: t("Prices, pick-up and opening hours", "Prijzen, afhalen en openingsuren", "Prix, retrait et heures d'ouverture"), icon: "books.vertical.fill", color: blue, page: t("industrias-coursebook-service-en", "industrias-coursebook-service")),
        Topic(title: t("Second-hand books", "Tweedehands boeken", "Livres d'occasion"), text: t("Buy or sell used books", "Koop of verkoop gebruikte boeken", "Achète ou vends des livres d'occasion"), icon: "arrow.3.trianglepath", color: teal, page: t("secondhand-book-sale", "tweedehandsboekenverkoop")),
        Topic(title: t("PAL sessions", "PAL-sessies", "Séances PAL"), text: t("Free help with first-year courses", "Gratis hulp bij vakken van het eerste jaar", "Aide gratuite pour les cours de première année"), icon: "lightbulb.fill", color: red, page: t("peer-assisted-learning", "peer-assisted-learning-2")),
        Topic(title: t("Education team", "Onderwijsteam", "Équipe enseignement"), text: t("Problems with a course or exam", "Problemen met een vak of examen", "Problèmes avec un cours ou un examen"), icon: "graduationcap.fill", color: purple, page: t("education", "onderwijs")),
        Topic(title: t("Money help", "Financiële hulp", "Aide financière"), text: t("Allowances for students", "Toelagen voor studenten", "Allocations pour étudiants"), icon: "eurosign.circle.fill", color: green, page: t("industria-supports-students-facing-financial-challenges", "industria-helpt-studenten-met-financiele-uitdagingen")),
        Topic(title: "Jobs", text: t("Internships and jobs", "Stages en jobs", "Stages et emplois"), icon: "briefcase.fill", color: navy, url: "https://br.industria.be/en/jobs-internships/"),
    ]),
    (t("Student life", "Studentenleven", "Vie étudiante"), [
        Topic(title: "Recup", text: t("Free shifts, prices and parties", "Vrije shiften, prijzen en feestjes", "Shifts libres, prix et soirées"), icon: "wineglass.fill", color: pink, page: recupPage),
        Topic(title: t("Ski trip", "Skireis", "Voyage au ski"), text: t("The yearly trip to the snow", "De jaarlijkse reis naar de sneeuw", "Le voyage annuel à la neige"), icon: "figure.skiing.downhill", color: blue, page: t("ski-en", "ski")),
        Topic(title: "Sport", text: t("Teams and tournaments", "Ploegen en toernooien", "Équipes et tournois"), icon: "soccerball", color: green, page: t("sport-en", "sport")),
        Topic(title: t("Recreation", "Ontspanning", "Détente"), text: t("Relaxed activities", "Rustige activiteiten", "Activités tranquilles"), icon: "theatermasks.fill", color: purple, page: t("ontspanning-en", "ontspanning")),
        Topic(title: t("Photos", "Foto's", "Photos"), text: t("Albums and aftermovies", "Albums en aftermovies", "Albums et aftermovies"), icon: "photo.on.rectangle.angled", color: red, page: t("media-en", "media")),
        Topic(title: "T-magazine", text: t("Read all the issues", "Lees alle edities", "Lis tous les numéros"), icon: "magazine.fill", color: teal, page: magazinePage),
        Topic(title: t("Songbook", "Liederboek", "Chansonnier"), text: t("Songs for a cantus, also offline", "Liederen voor een cantus, ook offline", "Chansons de cantus, aussi hors ligne"), icon: "music.note.list", color: green, page: songsPage),
        Topic(title: t("First years", "Eerstejaars", "Première année"), text: t("Getting started at Groep T", "Je start bij Groep T", "Bien débuter à Groep T"), icon: "hand.wave.fill", color: navy, page: t("first-year-working", "eerstejaarswerking")),
        Topic(title: t("International", "Internationaal", "International"), text: t("For international students", "Voor internationale studenten", "Pour les étudiants internationaux"), icon: "globe.europe.africa.fill", color: pink, page: t("international-en", "international")),
    ]),
    (t("The team", "Het team", "L'équipe"), [
        Topic(title: "Praesidium", text: t("Who runs Industria", "Wie Industria leidt", "Qui dirige Industria"), icon: "person.3.fill", color: navy, page: t("praesidium-en", "praesidium")),
        Topic(title: t("Join the team", "Word deel van het team", "Rejoins l'équipe"), text: t("Open functions and crew", "Open functies en medewerkers", "Postes ouverts et bénévoles"), icon: "hands.sparkles.fill", color: green, page: t("recruitment-en", "recruitment")),
        Topic(title: t("Elections", "Verkiezingen", "Élections"), text: t("How the next team is chosen", "Hoe het volgende team gekozen wordt", "Comment la prochaine équipe est choisie"), icon: "checkmark.square.fill", color: red, page: t("elections", "verkiezingen")),
        Topic(title: t("Questions", "Vragen", "Questions"), text: t("Answers you can search", "Antwoorden die je kunt doorzoeken", "Des réponses à parcourir"), icon: "questionmark.circle.fill", color: purple, page: t("faq-en", "faq")),
    ]),
] }

/// Every tile, for the search.
func associationPages(open: @escaping (String) -> Void, openLink: @escaping (String) -> Void) -> [Findable] {
    sections.flatMap(\.1).map { topic in
        Findable(title: topic.title, detail: topic.text) { if let page = topic.page { open(page) } else if let url = topic.url { openLink(url) } }
    }
}

private func title(of page: String) -> String {
    sections.flatMap(\.1).first { $0.page == page }?.title
        ?? page.replacingOccurrences(of: "-en$", with: "", options: .regularExpression).replacingOccurrences(of: "-", with: " ").capitalized
}

private func mapLink(_ place: String) -> String {
    "https://maps.apple.com/?q=" + place.addingPercentEncoding(withAllowedCharacters: .alphanumerics)!
}

struct AssociationView: View {
    @Environment(AppModel.self) private var model
    @Environment(\.openURL) private var openURL
    @Binding var path: [String]
    /// Opens the running game.
    let run: () -> Void
    @State private var page: WebPage?
    @State private var selected: IndustriaEvent?

    /// Pages of industria.be are part of the app and other web pages open over it. Email, phone
    /// and map links open their own apps.
    private func open(_ url: URL) {
        if let slug = IndustriaPages.slug(url) {
            path.append(slug)
        } else if Albums.isAlbum(url.absoluteString) {
            path.append(albumPage + url.absoluteString)
        } else if url.scheme == "https", url.host != "maps.apple.com" {
            page = WebPage(url: url)
        } else {
            openURL(url)
        }
    }

    /// Opens one of the app's own screens, or a web address.
    private func open(_ link: String) {
        if link.hasPrefix("@") { path.append(link) } else if let url = URL(string: link) { open(url) }
    }

    var body: some View {
        NavigationStack(path: $path) {
            overview
                .toolbar(.hidden, for: .navigationBar)
                .navigationDestination(for: String.self) { slug in
                    if slug == recupPage {
                        RecupView(onAbout: { path.append(t("recup-en", "recup")) }, onPrices: { path.append(recupPricesPage) })
                    } else if slug == recupPricesPage {
                        RecupPricesView()
                    } else if slug == shiftsPage {
                        OpenShiftsView { open($0) }
                    } else if slug == rewardsPage {
                        RewardsView(open: { open($0) }, onShifts: { path.append(shiftsPage) })
                    } else if slug == adminPage {
                        AdminView { open($0) }
                    } else if slug == magazinePage {
                        MagazineView { path.append(t("t-magazine-en", "t-magazine")) }
                    } else if slug == songsPage {
                        SongsView { path.append(songPage + $0.title) }
                    } else if slug.hasPrefix(songPage) {
                        SongView(title: String(slug.dropFirst(songPage.count)))
                    } else if slug.hasPrefix(albumPage), let url = URL(string: String(slug.dropFirst(albumPage.count))) {
                        AlbumView(url: url)
                    } else {
                        IndustriaPageView(slug: slug)
                            .navigationTitle(title(of: slug)).navigationBarTitleDisplayMode(.inline)
                            .environment(\.openURL, OpenURLAction { open($0); return .handled })
                    }
                }
        }
        .opens($page)
        .sheet(item: $selected) { EventDetail(event: $0) }
    }

    private var overview: some View {
        Page(title: "Industria", subtitle: t("Student association of Engineering Technology at Campus Groep T", "Studentenvereniging van Industriële Ingenieurswetenschappen op Campus Groep T", "Association étudiante de technologie de l'ingénieur au Campus Groep T"), logo: true) {
            if let figure = model.ownFigure { FigureCard(look: figure, run: run).id(figure) }
            if model.signUps != nil, let points = model.shifts?.points { crewPoints(points) }
            if model.signUps != nil && model.admin { adminCard }
            account
            if let ids = model.signUps {
                let events = model.upcoming.filter { ids.contains($0.id) }
                SectionTitle(t("Your sign-ups", "Jouw inschrijvingen", "Tes inscriptions"))
                if events.isEmpty { Text(t("You haven't signed up for any upcoming activity. Find one in Events.", "Je bent nog niet ingeschreven voor een komende activiteit. Zoek er een bij Events.", "Tu n'es inscrit à aucune activité à venir. Trouves-en une dans Events.")).foregroundStyle(.secondary) }
                ForEach(events) { event in EventCard(event: event) { selected = event } }
            }
            membership
            ForEach(sections, id: \.0) { name, topics in
                SectionTitle(name)
                LazyVGrid(columns: [GridItem(.flexible(), spacing: 10), GridItem(.flexible())], spacing: 10) {
                    ForEach(topics) { topic in
                        Button { if let page = topic.page { path.append(page) } else if let url = topic.url { open(url) } } label: { tile(topic) }
                            .buttonStyle(.plain).accessibilityLabel("\(topic.title), \(topic.text)")
                    }
                }
            }
            SectionTitle("Contact")
            VStack(alignment: .leading, spacing: 10) {
                Text(t("Industria room, module 4, Campus Groep T\nAndreas Vesaliusstraat 13, 3000 Leuven", "Industria-lokaal, module 4, Campus Groep T\nAndreas Vesaliusstraat 13, 3000 Leuven", "Local Industria, module 4, Campus Groep T\nAndreas Vesaliusstraat 13, 3000 Leuven"))
                buttons([
                    (t("Email", "E-mail", "E-mail"), "mailto:info@industria.be"), (t("Call", "Bellen", "Appeler"), "tel:+3216301048"),
                    (t("Map", "Kaart", "Carte"), mapLink("Andreas Vesaliusstraat 13, 3000 Leuven")),
                    ("Instagram", "https://instagram.com/industriavzw"), ("Facebook", "https://facebook.com/IndustriaLeuven"),
                ])
            }
            .cardStyle()
            Text(t("Test version. Not an official app of Industria or KU Leuven. Information comes from industria.be, which has the latest details.", "Testversie. Geen officiële app van Industria of KU Leuven. De informatie komt van industria.be, waar je de laatste details vindt.", "Version de test. Ce n'est pas une appli officielle d'Industria ou de KU Leuven. Les informations viennent d'industria.be, où tu trouveras les derniers détails."))
                .font(.footnote).foregroundStyle(.secondary).padding(.top, 8)
        }
    }

    /// What the student earned with shifts for Industria.
    private func crewPoints(_ points: Int) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(t("Your crew points", "Je crewpunten", "Tes points crew")).font(.headline)
            Text("\(points)").font(.system(size: 64, weight: .black))
            Text(t("Earn more by working a shift, and swap them for rewards.", "Verdien er meer met een shift en ruil ze voor beloningen.", "Gagne-en plus en faisant un shift et échange-les contre des récompenses."))
            HStack(spacing: 16) {
                Button { open(rewardsPage) } label: { Text(t("Rewards", "Beloningen", "Récompenses")).foregroundStyle(Color.logoRed) }
                    .buttonStyle(.borderedProminent).tint(.white)
                Button(t("Free shifts", "Vrije shiften", "Shifts libres")) { open(shiftsPage) }.tint(.white)
            }
            .padding(.top, 8)
        }
        .foregroundStyle(.white).padding(20).frame(maxWidth: .infinity, alignment: .leading)
        .background(alignment: .topTrailing) {
            // A large star that runs off the card.
            Image(systemName: "star.fill").font(.system(size: 130)).foregroundStyle(.white.opacity(0.18)).offset(x: 30, y: -30)
        }
        .background(Color.logoRed).clipShape(RoundedRectangle(cornerRadius: 18))
    }

    private var adminCard: some View {
        Button { path.append(adminPage) } label: {
            HStack(spacing: 14) {
                Image(systemName: "gearshape.2.fill").font(.title3).foregroundStyle(Color.accentColor)
                VStack(alignment: .leading, spacing: 2) {
                    Text(t("Admin", "Beheer", "Administration")).font(.headline)
                    Text(t("Activities, shifts and members", "Activiteiten, shiften en leden", "Activités, shifts et membres")).foregroundStyle(.secondary)
                }
            }
            .multilineTextAlignment(.leading).cardStyle()
        }
        .buttonStyle(.plain).accessibilityLabel(t("Admin", "Beheer", "Administration"))
    }

    private var account: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text(t("Your Industria account", "Je Industria-account", "Ton compte Industria")).font(.headline)
            if model.signUps != nil {
                Text(t("You're logged in.", "Je bent ingelogd.", "Tu es connecté."))
                if model.shifts?.points == nil { buttons([(t("Free shifts", "Vrije shiften", "Shifts libres"), shiftsPage), (t("Rewards", "Beloningen", "Récompenses"), rewardsPage)]) }
                buttons([(t("My shifts", "Mijn shiften", "Mes shifts"), Links.myShifts), (t("My account", "Mijn account", "Mon compte"), Links.account)])
                Button(t("Log out", "Uitloggen", "Se déconnecter")) { Task { await model.logOut() } }
            } else {
                Text(t("Log in to sign up for activities and see your sign-ups here.", "Log in om je in te schrijven voor activiteiten en je inschrijvingen hier te zien.", "Connecte-toi pour t'inscrire aux activités et voir tes inscriptions ici."))
                Button { open(Links.accountLogin) } label: {
                    Text(t("Log in", "Inloggen", "Se connecter")).frame(maxWidth: .infinity).foregroundStyle(Color(.systemBackground))
                }
                .buttonStyle(.borderedProminent).controlSize(.large)
                buttons([(t("Create account", "Account maken", "Créer un compte"), Links.accountRegister)])
            }
        }
        .cardStyle()
    }

    private var membership: some View {
        let year = academicYear(model.today)
        return VStack(alignment: .leading, spacing: 10) {
            Label(model.member ? t("You're a member", "Je bent lid", "Tu es membre") : t("Membership \(String(year))-\(String(year + 1))", "Lidmaatschap \(String(year))-\(String(year + 1))", "Affiliation \(String(year))-\(String(year + 1))"),
                  systemImage: model.member ? "checkmark.shield.fill" : "creditcard.fill").font(.headline)
            if model.member {
                Text(t("Academic year \(String(year))-\(String(year + 1))\n10% off at the Kursusdienst and a discount on activities.", "Academiejaar \(String(year))-\(String(year + 1))\n10% korting bij de Kursusdienst en korting op activiteiten.", "Année académique \(String(year))-\(String(year + 1))\n10 % de réduction au Kursusdienst et une réduction sur les activités."))
                Button(t("Order course books", "Cursussen bestellen", "Commander des syllabus")) { open(Links.books) }.buttonStyle(.borderedProminent).tint(.logoRed)
                if !model.memberConfirmed { Button(t("I'm not a member", "Ik ben geen lid", "Je ne suis pas membre")) { model.setMember(false) } }
                Text(model.memberConfirmed ? t("According to your Industria account.", "Volgens je Industria-account.", "Selon ton compte Industria.")
                    : t("You set this yourself, so it isn't proof of membership.", "Je hebt dit zelf ingesteld, dus het is geen bewijs van lidmaatschap.", "Tu l'as indiqué toi-même, ce n'est donc pas une preuve d'affiliation.")).font(.footnote)
            } else {
                Text(t("€13.33 for the whole academic year. You get 10% off at the Kursusdienst and a discount on activities.", "€13,33 voor het hele academiejaar. Je krijgt 10% korting bij de Kursusdienst en korting op activiteiten.", "13,33 € pour toute l'année académique. Tu as 10 % de réduction au Kursusdienst et une réduction sur les activités."))
                Button { model.setMember(true) } label: { Text(t("I'm already a member", "Ik ben al lid", "Je suis déjà membre")).foregroundStyle(Color(.systemBackground)) }
                    .buttonStyle(.borderedProminent)
                Button(t("Become a member", "Word lid", "Devenir membre")) { open(Links.membership) }.buttonStyle(.bordered)
            }
        }
        .foregroundStyle(model.member ? Color.white : .primary)
        .padding(16).frame(maxWidth: .infinity, alignment: .leading)
        .background(model.member ? Color.banner : .card, in: RoundedRectangle(cornerRadius: 18))
    }

    private func tile(_ topic: Topic) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Image(systemName: topic.icon).font(.title3).frame(height: 28).padding(.bottom, 6)
            Text(topic.title).font(.headline)
            Text(topic.text).font(.caption)
            Spacer(minLength: 0)
        }
        .multilineTextAlignment(.leading).foregroundStyle(.white).padding(14)
        .frame(maxWidth: .infinity, minHeight: 116, maxHeight: .infinity, alignment: .leading)
        .background(Color(hex: topic.color), in: RoundedRectangle(cornerRadius: 18))
    }

    private func buttons(_ links: [(String, String)]) -> some View {
        LazyVGrid(columns: [GridItem(.adaptive(minimum: 130), spacing: 8)], alignment: .leading, spacing: 8) {
            ForEach(links, id: \.0) { link in
                Button { open(link.1) } label: { Text(link.0).lineLimit(1).minimumScaleFactor(0.7).frame(maxWidth: .infinity) }
                    .buttonStyle(.bordered)
            }
        }
    }
}

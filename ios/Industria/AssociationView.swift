import SwiftUI

enum Links {
    static let kuLoket = "https://www.kuleuven.be/kuloket"
    static let mail = "https://outlook.office.com/mail/"
    static let books = "https://kd.industria.be/modules/"
    static let membership = "https://kd.industria.be/nl/winkelkarretje/?selected_modules%5B%5D=15"
    static let account = "https://app.industria.be/user/"
    static let accountLogin = "https://app.industria.be/user/login/?next=/activities/me/"
    static let accountRegister = "https://app.industria.be/user/register/"
    static let mySignUps = "https://app.industria.be/activities/me/"
    static let print = "https://print.kuleuven.be"
    static let printHelp = "https://www.kuleuven.be/print"
    static let myShifts = "https://app.industria.be/shifts/me/"
    static let allShifts = "https://app.industria.be/shifts/"
    static let myRewards = "https://app.industria.be/shifts/rewards/"
    /// KU Leuven Authenticator. Its App Store page has an Open button when it is installed.
    static let authenticator = "itms-apps://apps.apple.com/be/app/id1313409950"
}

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

/// AssociationScreen.kt has the same tiles.
private let sections: [(String, [Topic])] = [
    ("Study", [
        Topic(title: "Course books", text: "Prices, pick-up and opening hours", icon: "books.vertical.fill", color: blue, page: "industrias-coursebook-service-en"),
        Topic(title: "Second-hand books", text: "Buy or sell used books", icon: "arrow.3.trianglepath", color: teal, page: "secondhand-book-sale"),
        Topic(title: "PAL sessions", text: "Free help with first-year courses", icon: "lightbulb.fill", color: red, page: "peer-assisted-learning"),
        Topic(title: "Education team", text: "Problems with a course or exam", icon: "graduationcap.fill", color: purple, page: "education"),
        Topic(title: "Money help", text: "Allowances for students", icon: "eurosign.circle.fill", color: green, page: "industria-supports-students-facing-financial-challenges"),
        Topic(title: "Jobs", text: "Internships and jobs", icon: "briefcase.fill", color: navy, url: "https://br.industria.be/en/jobs-internships/"),
    ]),
    ("Student life", [
        Topic(title: "Recup", text: "The student bar", icon: "wineglass.fill", color: pink, page: "recup-en"),
        Topic(title: "Ski trip", text: "The yearly trip to the snow", icon: "figure.skiing.downhill", color: blue, page: "ski-en"),
        Topic(title: "Sport", text: "Teams and tournaments", icon: "soccerball", color: green, page: "sport-en"),
        Topic(title: "Recreation", text: "Relaxed activities", icon: "theatermasks.fill", color: purple, page: "ontspanning-en"),
        Topic(title: "Photos", text: "Albums and aftermovies", icon: "photo.on.rectangle.angled", color: red, page: "media-en"),
        Topic(title: "T-magazine", text: "The student magazine", icon: "magazine.fill", color: teal, page: "t-magazine-en"),
        Topic(title: "First years", text: "Getting started at Groep T", icon: "hand.wave.fill", color: navy, page: "first-year-working"),
        Topic(title: "International", text: "For international students", icon: "globe.europe.africa.fill", color: pink, page: "international-en"),
    ]),
    ("The team", [
        Topic(title: "Praesidium", text: "Who runs Industria", icon: "person.3.fill", color: navy, page: "praesidium-en"),
        Topic(title: "Join the team", text: "Open functions and crew", icon: "hands.sparkles.fill", color: green, page: "recruitment-en"),
        Topic(title: "Elections", text: "How the next team is chosen", icon: "checkmark.square.fill", color: red, page: "elections"),
        Topic(title: "Questions", text: "Answers you can search", icon: "questionmark.circle.fill", color: purple, page: "faq-en"),
    ]),
]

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
    @State private var path: [String] = []
    @State private var page: WebPage?
    @State private var selected: IndustriaEvent?

    /// Pages of industria.be are part of the app and other web pages open over it. Email, phone
    /// and map links open their own apps.
    private func open(_ url: URL) {
        if let slug = IndustriaPages.slug(url) {
            path.append(slug)
        } else if url.scheme == "https", url.host != "maps.apple.com" {
            page = WebPage(url: url)
        } else {
            openURL(url)
        }
    }

    private func open(_ link: String) { if let url = URL(string: link) { open(url) } }

    var body: some View {
        NavigationStack(path: $path) {
            overview
                .toolbar(.hidden, for: .navigationBar)
                .navigationDestination(for: String.self) { slug in
                    IndustriaPageView(slug: slug)
                        .navigationTitle(title(of: slug)).navigationBarTitleDisplayMode(.inline)
                        .environment(\.openURL, OpenURLAction { open($0); return .handled })
                }
        }
        .opens($page)
        .sheet(item: $selected) { EventDetail(event: $0) }
    }

    private var overview: some View {
        Page(title: "Industria", subtitle: "Student association of Engineering Technology at Campus Groep T", logo: true) {
            account
            if let ids = model.signUps {
                let events = model.upcoming.filter { ids.contains($0.id) }
                SectionTitle("Your sign-ups")
                if events.isEmpty { Text("You haven't signed up for any upcoming activity. Find one in Events.").foregroundStyle(.secondary) }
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
                Text("Industria room, module 4, Campus Groep T\nAndreas Vesaliusstraat 13, 3000 Leuven")
                buttons([
                    ("Email", "mailto:info@industria.be"), ("Call", "tel:+3216301048"),
                    ("Map", mapLink("Andreas Vesaliusstraat 13, 3000 Leuven")),
                    ("Instagram", "https://instagram.com/industriavzw"), ("Facebook", "https://facebook.com/IndustriaLeuven"),
                ])
            }
            .cardStyle()
            Text("Test version. Not an official app of Industria or KU Leuven. Information comes from industria.be, which has the latest details.")
                .font(.footnote).foregroundStyle(.secondary).padding(.top, 8)
        }
    }

    private var account: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text("Your Industria account").font(.headline)
            if model.signUps != nil {
                Text(model.shifts?.points.map { "You're logged in and have \($0) points." } ?? "You're logged in.")
                buttons([("My shifts", Links.myShifts), ("Find a shift", Links.allShifts), ("My rewards", Links.myRewards), ("My account", Links.account)])
                Button("Log out") { Task { await model.logOut() } }
            } else {
                Text("Log in to sign up for activities and see your sign-ups here.")
                Button { open(Links.accountLogin) } label: {
                    Text("Log in").frame(maxWidth: .infinity).foregroundStyle(Color(.systemBackground))
                }
                .buttonStyle(.borderedProminent).controlSize(.large)
                buttons([("Create account", Links.accountRegister)])
            }
        }
        .cardStyle()
    }

    private var membership: some View {
        let year = academicYear(model.today)
        return VStack(alignment: .leading, spacing: 10) {
            Label(model.member ? "You're a member" : "Membership \(String(year))-\(String(year + 1))",
                  systemImage: model.member ? "checkmark.shield.fill" : "creditcard.fill").font(.headline)
            if model.member {
                Text("Academic year \(String(year))-\(String(year + 1))\n10% off at the Kursusdienst and a discount on activities.")
                Button("Order course books") { open(Links.books) }.buttonStyle(.borderedProminent).tint(.logoRed)
                Button("I'm not a member") { model.setMember(false) }
                Text("You set this yourself, so it isn't proof of membership.").font(.footnote)
            } else {
                Text("€13.33 for the whole academic year. You get 10% off at the Kursusdienst and a discount on activities.")
                Button { model.setMember(true) } label: { Text("I'm already a member").foregroundStyle(Color(.systemBackground)) }
                    .buttonStyle(.borderedProminent)
                Button("Become a member") { open(Links.membership) }.buttonStyle(.bordered)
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

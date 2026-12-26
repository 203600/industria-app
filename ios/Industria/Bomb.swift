import SwiftUI

/// The ticking bomb: name something from the category and pass the phone on before it goes off. Bomb.kt has the same categories.
enum Bomb {
    /// How long the bomb ticks, in seconds. Nobody may know.
    static func fuse() -> Double { .random(in: 15...50) }

    /// The pause until the next tick. It gets shorter, but never gives away the exact end.
    static func pause(_ passed: Double) -> Double { min(max(1 - passed / 60, 0.28), 1) }

    static func category(_ used: Set<String>) -> String {
        let fresh = categories.filter { !used.contains($0) }
        return (fresh.isEmpty ? categories : fresh).randomElement()!
    }

    static var categories: [String] { [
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
    ] }
}

/// The game stops when the student leaves the screen, so that the bomb never goes off elsewhere.
struct BombView: View {
    @Environment(AppModel.self) private var model
    @State private var fuse = Fuse.ready
    @State private var category = ""
    @State private var pulse = 1.0
    @State private var burst = 0.0

    private enum Fuse { case ready, ticking, exploded }

    private var title: String {
        switch fuse {
        case .ready: return t("Name something from the category and pass the phone on. Whoever holds it when it goes off, loses.", "Noem iets uit de categorie en geef de gsm door. Wie hem vastheeft als de bom ontploft, verliest.", "Cite quelque chose de la catégorie et passe le téléphone. Celui qui le tient quand la bombe explose a perdu.")
        case .ticking: return category
        case .exploded: return t("BOOM!", "BOEM!", "BOUM !")
        }
    }

    private var hint: String {
        switch fuse {
        case .ready: return " "
        case .ticking: return t("Name one and pass it on!", "Noem er een en geef door!", "Cites-en un et passe !")
        case .exploded: return t("Whoever holds the phone loses.", "Wie de gsm vastheeft, verliest.", "Celui qui tient le téléphone a perdu.")
        }
    }

    var body: some View {
        let exploded = fuse == .exploded
        VStack(spacing: 20) {
            Text(title).font(fuse == .ready ? .title3 : fuse == .ticking ? .largeTitle.bold() : .system(size: 60, weight: .black))
            Canvas { context, size in
                if exploded { Self.explosion(&context, size, burst) } else { Self.bomb(&context, size, lit: fuse == .ticking) }
            }
            .frame(width: 240, height: 240).scaleEffect(pulse).accessibilityHidden(true)
            Text(hint)
            if fuse != .ticking {
                Button {
                    category = Bomb.category(model.bombCategories)
                    model.bombCategories.insert(category)
                    fuse = .ticking
                } label: {
                    Text(exploded ? t("Play again", "Nog eens", "Rejouer") : t("Light the fuse", "Steek de lont aan", "Allumer la mèche"))
                        .foregroundStyle(exploded ? Color.logoRed : .white).frame(maxWidth: .infinity)
                }
                .buttonStyle(.borderedProminent).tint(exploded ? .white : .logoRed).controlSize(.large)
            }
        }
        .multilineTextAlignment(.center).foregroundStyle(.white).padding(24)
        .frame(maxWidth: .infinity, maxHeight: .infinity).background(exploded ? Color.logoRed : Color(hex: 0x18181B))
        .navigationTitle(t("Ticking bomb", "Tikkende bom", "Bombe à retardement")).navigationBarTitleDisplayMode(.inline)
        .task(id: fuse) { await run() }
        .onDisappear { UIApplication.shared.isIdleTimerDisabled = false }
    }

    private func run() async {
        UIApplication.shared.isIdleTimerDisabled = fuse == .ticking
        switch fuse {
        case .ready: break
        case .ticking:
            let length = Bomb.fuse(), tick = UIImpactFeedbackGenerator(style: .medium)
            var passed = 0.0
            while passed < length {
                tick.impactOccurred()
                let pause = min(Bomb.pause(passed), length - passed)
                pulse = 1.12
                withAnimation(.easeOut(duration: pause * 0.66)) { pulse = 1 }
                guard (try? await Task.sleep(for: .seconds(pause))) != nil else { return }
                passed += pause
            }
            fuse = .exploded
        case .exploded:
            burst = 0
            let boom = UIImpactFeedbackGenerator(style: .heavy)
            // Drawn step by step, because a Canvas doesn't follow an animation.
            for step in 1...16 {
                if step % 4 == 1 { boom.impactOccurred() }
                burst = Double(step) / 16
                guard (try? await Task.sleep(for: .milliseconds(33))) != nil else { return }
            }
        }
    }

    // MARK: Drawing. BombScreen.kt draws the same.

    private static func circle(_ at: CGPoint, _ radius: Double) -> Path {
        Path(ellipseIn: CGRect(x: at.x - radius, y: at.y - radius, width: radius * 2, height: radius * 2))
    }

    private static func line(_ context: inout GraphicsContext, _ from: CGPoint, _ to: CGPoint, _ width: Double, _ color: Color, round: Bool = true) {
        context.stroke(Path { $0.move(to: from); $0.addLine(to: to) }, with: .color(color), style: StrokeStyle(lineWidth: width, lineCap: round ? .round : .butt))
    }

    private static func rays(_ context: inout GraphicsContext, _ at: CGPoint, _ length: Double, _ count: Int) {
        for index in 0..<count {
            let angle = 2 * Double.pi * Double(index) / Double(count), far = length * (index % 2 == 0 ? 1 : 0.75)
            line(&context, at, CGPoint(x: at.x + cos(angle) * far, y: at.y + sin(angle) * far), length * 0.13, Color(hex: 0xFACC15))
        }
    }

    private static func bomb(_ context: inout GraphicsContext, _ size: CGSize, lit: Bool) {
        let r = size.width * 0.33, middle = CGPoint(x: size.width * 0.46, y: size.height * 0.6)
        func from(_ point: CGPoint, _ x: Double, _ y: Double) -> CGPoint { CGPoint(x: point.x + r * x, y: point.y + r * y) }
        let neck = from(middle, 0.72, -0.72), end = from(neck, 0.42, -0.5)
        line(&context, neck, end, r * 0.12, Color(hex: 0xD6D3D1))
        line(&context, middle, from(middle, 0.8, -0.8), r * 0.5, Color(hex: 0x52525B), round: false)
        context.fill(circle(middle, r), with: .color(Color(hex: 0x3F3F46)))
        context.fill(circle(from(middle, -0.4, -0.4), r * 0.2), with: .color(.white.opacity(0.25)))
        if lit { rays(&context, end, r * 0.5, 8) }
    }

    private static func explosion(_ context: inout GraphicsContext, _ size: CGSize, _ progress: Double) {
        let middle = CGPoint(x: size.width / 2, y: size.height / 2)
        rays(&context, middle, size.width * 0.46 * progress, 14)
        context.fill(circle(middle, size.width * 0.3 * progress), with: .color(Color(hex: 0xFACC15)))
        context.fill(circle(middle, size.width * 0.17 * progress), with: .color(.white))
    }
}

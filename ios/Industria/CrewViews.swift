import SwiftUI

private func points(_ count: Int) -> String {
    count == 1 ? t("1 point", "1 punt", "1 point") : t("\(count) points", "\(count) punten", "\(count) points")
}

private struct CrewPage<Content: View>: View {
    let title: String
    @ViewBuilder let content: Content

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 10) { content }
                .frame(maxWidth: .infinity, alignment: .leading).padding(.horizontal, 20).padding(.vertical, 12)
        }
        .background(Color.page)
        .navigationTitle(title).navigationBarTitleDisplayMode(.inline)
    }
}

private struct LoginNote: View {
    let open: (String) -> Void
    var body: some View {
        Text(t("Log in to Industria to see this.", "Log in bij Industria om dit te zien.", "Connecte-toi à Industria pour voir ceci."))
        WideButton(t("Log in", "Inloggen", "Se connecter")) { open(Links.accountLogin) }
    }
}

private struct WideButton: View {
    let label: String
    let action: () -> Void
    init(_ label: String, action: @escaping () -> Void) {
        self.label = label
        self.action = action
    }
    var body: some View {
        Button(action: action) { Text(label).frame(maxWidth: .infinity).foregroundStyle(Color(.systemBackground)) }
            .buttonStyle(.borderedProminent).controlSize(.large)
    }
}

/// The shifts that still need people.
struct OpenShiftsView: View {
    @Environment(AppModel.self) private var model
    let open: (String) -> Void

    var body: some View {
        CrewPage(title: t("Free shifts", "Vrije shiften", "Shifts libres")) {
            if model.signUps == nil {
                LoginNote(open: open)
            } else {
                // Loads again after the student signed up on Industria's page.
                Loaded(load: { try await model.openShifts() }) { list($0) }.id(model.shifts?.shifts.map(\.id))
            }
        }
    }

    @ViewBuilder private func list(_ all: [OpenShift]) -> some View {
        let free = all.filter { $0.free > 0 && $0.start > model.now }.sorted { $0.start < $1.start }
        if free.isEmpty {
            Text(t("No free shifts right now. New ones appear here when Industria adds them.", "Geen vrije shiften op dit moment. Nieuwe verschijnen hier zodra Industria ze toevoegt.", "Pas de shift libre pour le moment. Les nouveaux apparaîtront ici dès qu'Industria les ajoute.")).foregroundStyle(.secondary)
        }
        ForEach(Array(free.enumerated()), id: \.element) { index, shift in
            if index == 0 || shift.start.daysAfter(free[index - 1].start) != 0 { SectionTitle(shift.start.relative(to: model.today)) }
            card(shift)
        }
        Button(t("All shifts on Industria's site", "Alle shiften op de site van Industria", "Tous les shifts sur le site d'Industria")) { open(Links.allShifts) }.padding(.top, 8)
    }

    private func card(_ shift: OpenShift) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            HStack(alignment: .firstTextBaseline, spacing: 12) {
                Text(shift.title).font(.headline)
                Spacer(minLength: 0)
                if let earned = shift.points { Text(points(earned)).bold().foregroundStyle(Color.accentColor) }
            }
            if !shift.activity.isEmpty { Text(shift.activity).foregroundStyle(.secondary) }
            Text([shift.start.clock, shift.end?.clock].compactMap { $0 }.joined(separator: " – "))
            if let about = shift.description { Text(about).font(.footnote).foregroundStyle(.secondary) }
            HStack(spacing: 12) {
                Text(shift.places == 1 ? t("1 place, still free", "1 plaats, nog vrij", "1 place, encore libre")
                     : t("\(shift.free) of \(shift.places) places free", "\(shift.free) van \(shift.places) plaatsen vrij", "\(shift.free) places libres sur \(shift.places)"))
                    .font(.subheadline.weight(.medium))
                Spacer(minLength: 0)
                Button { open(shift.url) } label: { Text(t("Sign up", "Inschrijven", "S'inscrire")).foregroundStyle(Color(.systemBackground)) }
                    .buttonStyle(.borderedProminent)
            }
            .padding(.top, 4)
        }
        .cardStyle()
    }
}

/// What the student can get for crew points.
struct RewardsView: View {
    @Environment(AppModel.self) private var model
    let open: (String) -> Void
    let onShifts: () -> Void

    var body: some View {
        CrewPage(title: t("Rewards", "Beloningen", "Récompenses")) {
            if model.signUps == nil { LoginNote(open: open) } else { Loaded(load: { try await model.rewards() }) { list($0) } }
        }
    }

    @ViewBuilder private func list(_ rewards: [Reward]) -> some View {
        let mine = model.shifts?.points
        if let mine { Text(t("You have \(points(mine)).", "Je hebt \(points(mine)).", "Tu as \(points(mine)).")).font(.headline) }
        if rewards.isEmpty { Text(t("No rewards right now.", "Geen beloningen op dit moment.", "Pas de récompense pour le moment.")).foregroundStyle(.secondary) }
        ForEach(rewards, id: \.self) { reward in
            VStack(alignment: .leading, spacing: 6) {
                HStack(alignment: .firstTextBaseline, spacing: 12) {
                    Text(reward.title).font(.headline)
                    Spacer(minLength: 0)
                    Text(points(reward.points)).bold().foregroundStyle(Color.accentColor)
                }
                if let about = reward.description { Text(about).foregroundStyle(.secondary) }
                if let mine {
                    let missing = reward.points - mine
                    if missing > 0 { ProgressView(value: Double(max(mine, 0)), total: Double(reward.points)) }
                    Text(missing > 0 ? t("\(points(missing)) to go", "Nog \(points(missing))", "Encore \(points(missing))") : t("You have enough points", "Je hebt genoeg punten", "Tu as assez de points"))
                        .font(.subheadline.weight(.medium))
                }
            }
            .cardStyle()
        }
        Text(t("You ask for a reward by email, on Industria's page. Someone from Industria then confirms it.", "Je vraagt een beloning aan per e-mail, op de pagina van Industria. Iemand van Industria bevestigt ze dan.", "Tu demandes une récompense par e-mail, sur la page d'Industria. Quelqu'un d'Industria la confirme ensuite.")).foregroundStyle(.secondary)
        WideButton(t("Ask for a reward", "Beloning aanvragen", "Demander une récompense")) { open(Links.myRewards) }
        Button(t("Earn more points with a shift", "Verdien meer punten met een shift", "Gagne plus de points avec un shift"), action: onShifts).padding(.top, 4)
    }
}

/// For people who run Industria's site. The app shows how full the shifts are. Changing something happens on
/// the site's own pages, opened in the app, so the site keeps deciding who may do what.
struct AdminView: View {
    @Environment(AppModel.self) private var model
    let open: (String) -> Void

    var body: some View {
        CrewPage(title: t("Admin", "Beheer", "Administration")) {
            SectionTitle(t("Manage", "Beheren", "Gérer"))
            link(t("Activities", "Activiteiten", "Activités"), t("Activities, forms, templates and places", "Activiteiten, formulieren, templates en locaties", "Activités, formulaires, modèles et lieux"), "party.popper.fill", "activities/")
            link(t("Shifts and rewards", "Shiften en beloningen", "Shifts et récompenses"), t("Shifts, who does them, and claimed rewards", "Shiften, deelnemers en aangevraagde beloningen", "Shifts, participants et récompenses demandées"), "briefcase.fill", "shifts/")
            link(t("Message of the day", "Bericht van de dag", "Message du jour"), nil, "megaphone.fill", "user_management/messageoftheday/")
            link(t("Students", "Studenten", "Étudiants"), nil, "graduationcap.fill", "user_management/student/")
            link(t("Accounts", "Gebruikers", "Comptes"), nil, "person.crop.circle.fill", "auth/user/")
            link(t("Everything", "Alles", "Tout"), t("The site's whole admin page", "De volledige beheerpagina van de site", "Toute la page d'administration du site"), "gearshape.2.fill", "")
            SectionTitle(t("How full are the shifts?", "Hoe vol zitten de shiften?", "Les shifts sont-ils complets ?"))
            Loaded(load: { try await model.openShifts() }) { occupation($0) }
        }
    }

    private func link(_ title: String, _ text: String?, _ icon: String, _ path: String) -> some View {
        Button { open(Links.admin + path) } label: {
            HStack(spacing: 14) {
                Image(systemName: icon).font(.title3).foregroundStyle(Color.accentColor).frame(width: 30)
                VStack(alignment: .leading, spacing: 2) {
                    Text(title).font(.headline)
                    if let text { Text(text).font(.subheadline).foregroundStyle(.secondary) }
                }
            }
            .multilineTextAlignment(.leading).cardStyle()
        }
        .buttonStyle(.plain)
    }

    @ViewBuilder private func occupation(_ all: [OpenShift]) -> some View {
        let coming = all.filter { $0.start > model.now }.sorted { $0.start < $1.start }
        let activities = Dictionary(grouping: coming, by: \.activityId).values.sorted { $0[0].start < $1[0].start }
        if activities.isEmpty { Text(t("There are no coming shifts.", "Er zijn geen komende shiften.", "Il n'y a pas de shift à venir.")).foregroundStyle(.secondary) }
        ForEach(activities, id: \.self) { shifts in
            let taken = shifts.map(\.taken).reduce(0, +), places = shifts.map(\.places).reduce(0, +)
            Button { open(shifts[0].url) } label: {
                VStack(alignment: .leading, spacing: 6) {
                    Text(shifts[0].activity).font(.headline)
                    Text(shifts[0].start.relative(to: model.today)).foregroundStyle(.secondary)
                    if places > 0 { ProgressView(value: Double(min(taken, places)), total: Double(places)) }
                    Text(t("\(taken) of \(places) places taken", "\(taken) van \(places) plaatsen bezet", "\(taken) places prises sur \(places)")).font(.subheadline.weight(.medium))
                }
                .multilineTextAlignment(.leading).cardStyle()
            }
            .buttonStyle(.plain)
        }
    }
}

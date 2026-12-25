import SwiftUI

struct AlmaView: View {
    @Environment(AppModel.self) private var model
    @State private var chosen: Date?

    /// Until the student picks a day, this is the first day with a menu.
    @State private var next: Date?

    private var restaurant: String { model.settings.almaRestaurant }
    private var day: Date { chosen ?? next ?? model.today }

    private func load() async throws -> [Dish] {
        if let chosen { return try await Alma.day(restaurant, chosen).menu }
        guard let (first, menu) = try await Alma.nextMenu(restaurant, from: model.today) else { return [] }
        next = first
        return menu
    }

    private func move(_ days: Int) { chosen = leuvenCalendar.date(byAdding: .day, value: days, to: day) }

    var body: some View {
        @Bindable var model = model
        ScrollView {
            VStack(alignment: .leading, spacing: 10) {
                Picker("Restaurant", selection: $model.settings.almaRestaurant) {
                    ForEach(Alma.restaurants, id: \.0) { Text($0.1).tag($0.0) }
                }
                .pickerStyle(.menu).buttonStyle(.bordered)
                HStack {
                    Button(t("Previous day", "Vorige dag", "Jour précédent"), systemImage: "chevron.left") { move(-1) }.disabled(day <= model.today)
                    Text(day.relative(to: model.today)).font(.headline).frame(maxWidth: .infinity)
                    Button(t("Next day", "Volgende dag", "Jour suivant"), systemImage: "chevron.right") { move(1) }
                }
                .labelStyle(.iconOnly).padding(.vertical, 6)
                Loaded(load: load) { menu in
                    if menu.isEmpty {
                        Text(chosen == nil ? t("No menu planned yet.", "Nog geen menu gepland.", "Pas encore de menu prévu.") : t("No menu for this day. The restaurant is probably closed.", "Geen menu voor deze dag. Het restaurant is waarschijnlijk gesloten.", "Pas de menu pour ce jour. Le restaurant est probablement fermé.")).foregroundStyle(.secondary)
                    } else {
                        if chosen == nil && day != model.today {
                            Text(t("No menu until then, so this is the next one.", "Tot dan is er geen menu, dus dit is het volgende.", "Pas de menu d'ici là, voici donc le prochain.")).foregroundStyle(.secondary)
                        }
                        ForEach(Array(menu.enumerated()), id: \.offset) { index, dish in
                            if index == 0 || menu[index - 1].category != dish.category { SectionTitle(dish.category) }
                            DishRow(dish: dish)
                        }
                        Text(t("Prices for KU Leuven students and staff. Source: alma.be", "Prijzen voor studenten en personeel van KU Leuven. Bron: alma.be", "Prix pour les étudiants et le personnel de KU Leuven. Source : alma.be")).font(.footnote).foregroundStyle(.secondary)
                    }
                }
                .id("\(restaurant) \(chosen?.timeIntervalSince1970 ?? 0)")
            }
            .frame(maxWidth: .infinity, alignment: .leading).padding(20)
        }
        .onChange(of: restaurant) { next = nil }
        .background(Color.page)
        .navigationTitle(t("Alma menu", "Alma-menu", "Menu Alma")).navigationBarTitleDisplayMode(.inline)
    }
}

private struct DishRow: View {
    @Environment(AppModel.self) private var model
    let dish: Dish

    var body: some View {
        HStack(spacing: 12) {
            AsyncImage(url: dish.imageURL) { $0.resizable().scaledToFill() } placeholder: { Color(.tertiarySystemFill) }
                .frame(width: 60, height: 60).clipShape(RoundedRectangle(cornerRadius: 14)).accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 2) {
                Text(dish.name).font(.headline)
                if !dish.labels.isEmpty { Text(dish.labels.joined(separator: " · ")).font(.caption).foregroundStyle(.secondary) }
            }
            Spacer()
            if let price = dish.prices.first { Text(price).font(.headline).foregroundStyle(Color.accentColor) }
            let favourite = model.settings.isFavourite(dish)
            Button(favourite ? t("Remove \(dish.name) from favourites", "\(dish.name) uit favorieten halen", "Retirer \(dish.name) des favoris")
                   : t("Add \(dish.name) to favourites", "\(dish.name) als favoriet bewaren", "Ajouter \(dish.name) aux favoris"), systemImage: favourite ? "heart.fill" : "heart") {
                model.settings.toggleFavourite(dish)
            }
            .labelStyle(.iconOnly).buttonStyle(.borderless).foregroundStyle(favourite ? Color.logoRed : .secondary)
        }
        .cardStyle()
    }
}

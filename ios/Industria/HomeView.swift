import SwiftUI

struct HomeView: View {
    @Environment(AppModel.self) private var model
    @Binding var tab: AppTab
    @Binding var toledoPath: [ToledoRoute]
    @AppStorage("darkMode") private var darkMode = false
    @Environment(\.openURL) private var openURL
    @State private var page: WebPage?
    @State private var selected: IndustriaEvent?
    @State private var printing = false

    var body: some View {
        let today = model.items(on: model.today)
        Page(title: "Industria", subtitle: model.today.long, logo: true) {
            if model.upcoming.isEmpty {
                Text("No upcoming activities on the website right now.").foregroundStyle(.secondary)
            } else {
                ScrollView(.horizontal, showsIndicators: false) {
                    LazyHStack(spacing: 12) {
                        ForEach(model.upcoming.prefix(5)) { event in
                            Button { selected = event } label: { HeroCard(event: event, now: model.now) }
                                .buttonStyle(.plain)
                                .containerRelativeFrame(.horizontal) { width, _ in width - 28 }
                        }
                    }
                    .scrollTargetLayout()
                }
                .scrollTargetBehavior(.viewAligned)
                .scrollClipDisabled()
            }
            HStack(spacing: 8) {
                Tile(label: "Toledo", icon: "graduationcap.fill") { tab = .toledo }
                Tile(label: "Mail", icon: "envelope.fill") { openMail($page) }
                Tile(label: "Books", icon: "books.vertical.fill") { page = WebPage(Links.books) }
                Tile(label: "Alma", icon: "fork.knife") {
                    toledoPath = [.alma]
                    tab = .toledo
                }
                Tile(label: "Print", icon: "printer.fill") { printing = true }
            }
            Button("KU Leuven Authenticator", systemImage: "key.fill") { openURL(URL(string: Links.authenticator)!) }
                .font(.footnote)
            HStack(alignment: .lastTextBaseline) {
                SectionTitle("Today")
                Spacer()
                Button("Full agenda") { tab = .agenda }
            }
            if today.isEmpty {
                Text(model.hasTimetable ? "Nothing planned today." : "No Industria activities today.").foregroundStyle(.secondary)
            }
            DayList(items: today, day: model.today) { selected = $0 }
            if !model.hasTimetable {
                Button { tab = .toledo } label: {
                    VStack(alignment: .leading, spacing: 4) {
                        Text("Add your class timetable").font(.headline)
                        Text("See classes and activities together, and which ones overlap.")
                    }
                    .multilineTextAlignment(.leading).cardStyle()
                }
                .buttonStyle(.plain)
            }
        }
        .overlay(alignment: .topTrailing) {
            Button(darkMode ? "Switch to light mode" : "Switch to dark mode", systemImage: darkMode ? "sun.max.fill" : "moon.fill") {
                darkMode.toggle()
            }
            .labelStyle(.iconOnly).font(.title3).padding(12)
            .background(Color.card, in: Circle()).padding(.top, 16).padding(.trailing, 20)
        }
        .refreshable { await model.refresh() }
        .opens($page)
        .sheet(isPresented: $printing) {
            PrintView().overlay(alignment: .topTrailing) { Button("Done") { printing = false }.padding(20) }
        }
        .sheet(item: $selected) { EventDetail(event: $0) }
    }
}

private struct HeroCard: View {
    let event: IndustriaEvent
    let now: Date

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(event.countdown(now)).font(.caption.weight(.semibold)).foregroundStyle(.white)
                .padding(.horizontal, 10).padding(.vertical, 5).background(Color.logoRed, in: Capsule())
            Spacer(minLength: 24)
            Text(event.title).font(.title2.bold()).lineLimit(2)
            Text([event.dateText, event.location].compactMap { $0 }.joined(separator: "\n")).font(.subheadline).lineLimit(3)
            ClashPill(event: event).padding(.top, 2)
        }
        .foregroundStyle(.white).multilineTextAlignment(.leading)
        .padding(16).frame(maxWidth: .infinity, minHeight: 230, alignment: .leading)
        .background {
            EventImage(event: event).overlay(
                LinearGradient(colors: [.banner.opacity(0.25), .banner.opacity(0.95)], startPoint: .top, endPoint: .bottom))
        }
        .clipShape(RoundedRectangle(cornerRadius: 24)).contentShape(RoundedRectangle(cornerRadius: 24))
    }
}

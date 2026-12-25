import SwiftUI

/// What the finger picker decides. FingerPicker.kt has the same choices.
enum PickMode: CaseIterable {
    case one, twoTeams, threeTeams, order

    var teams: Int { self == .twoTeams ? 2 : self == .threeTeams ? 3 : 0 }
    var minimum: Int { max(teams, 2) }

    var label: String {
        switch self {
        case .one: return t("One person", "Eén persoon", "Une personne")
        case .order: return t("Order", "Volgorde", "Ordre")
        default: return t("\(teams) teams", "\(teams) teams", "\(teams) équipes")
        }
    }

    /// A number for each picked finger: its team from 0, its turn from 1, or 0 for the only one picked.
    func pick<Finger: Hashable>(_ fingers: [Finger]) -> [Finger: Int] {
        let order = Array(fingers.shuffled().enumerated())
        switch self {
        case .one: return Dictionary(uniqueKeysWithValues: order.prefix(1).map { ($0.element, 0) })
        case .order: return Dictionary(uniqueKeysWithValues: order.map { ($0.element, $0.offset + 1) })
        default: return Dictionary(uniqueKeysWithValues: order.map { ($0.element, $0.offset % teams) })
        }
    }
}

private struct Finger: Identifiable {
    let id: ObjectIdentifier
    var at: CGPoint
    let color: Int
    let since: Date
}

/// Reports where all fingers are. SwiftUI's own gestures follow only one or two.
private struct Touches: UIViewRepresentable {
    let onChange: ([(ObjectIdentifier, CGPoint)]) -> Void

    final class Pad: UIView {
        var onChange: ([(ObjectIdentifier, CGPoint)]) -> Void = { _ in }
        // In the order in which the fingers came down.
        private var down: [UITouch] = []

        private func report() { onChange(down.map { (ObjectIdentifier($0), $0.location(in: self)) }) }

        override func touchesBegan(_ touches: Set<UITouch>, with event: UIEvent?) { down += touches; report() }
        override func touchesMoved(_ touches: Set<UITouch>, with event: UIEvent?) { report() }
        override func touchesEnded(_ touches: Set<UITouch>, with event: UIEvent?) { down.removeAll(where: touches.contains); report() }
        override func touchesCancelled(_ touches: Set<UITouch>, with event: UIEvent?) { down.removeAll(where: touches.contains); report() }
    }

    func makeUIView(context: Context) -> Pad {
        let pad = Pad()
        pad.isMultipleTouchEnabled = true
        pad.backgroundColor = .clear
        return pad
    }

    func updateUIView(_ pad: Pad, context: Context) { pad.onChange = onChange }
}

private struct Picked {
    let fingers: [Finger]
    let numbers: [ObjectIdentifier: Int]
    let at: Date
}

struct PickerView: View {
    @State private var mode = PickMode.one
    @State private var fingers: [Finger] = []
    /// The fingers at the moment of picking, so that the result stays after they are lifted.
    @State private var picked: Picked?
    @State private var countingSince: Date?
    /// Nothing moves any more, so the screen isn't drawn again and again.
    @State private var still = true

    /// The pauses between the ticks before the app picks, shorter and shorter.
    private static let ticks = [0.5, 0.45, 0.4, 0.35, 0.3, 0.2, 0.15, 0.1, 0.05]
    private static let pickAfter = ticks.reduce(0, +)
    /// How long the result moves before it stands still.
    private static let burst = 0.9
    private static let colors = [0xD23850, 0x3B66E0, 0x16A34A, 0xDB2777, 0x0D9488, 0x9333EA, 0x64748B, 0x0284C7]

    private struct Wait: Equatable {
        let fingers: [ObjectIdentifier]
        let mode: PickMode
    }

    var body: some View {
        VStack(spacing: 0) {
            Picker(t("What to pick", "Wat kiezen", "Que choisir"), selection: $mode) {
                ForEach(PickMode.allCases, id: \.self) { Text($0.label) }
            }
            .pickerStyle(.segmented).padding()
            ZStack {
                Color.black
                TimelineView(.animation(paused: still)) { timeline in
                    Canvas { context, size in draw(&context, size, timeline.date) }
                }
                if fingers.isEmpty {
                    if picked == nil {
                        Text(t("Everyone puts one finger here and holds it still", "Iedereen legt hier één vinger en houdt die stil", "Chacun pose un doigt ici et ne bouge plus"))
                            .font(.title2.bold()).multilineTextAlignment(.center).foregroundStyle(.white).padding(32)
                    } else {
                        Text(t("Touch the screen to go again", "Raak het scherm aan om opnieuw te kiezen", "Touche l'écran pour recommencer"))
                            .foregroundStyle(.white).padding(24).frame(maxHeight: .infinity, alignment: .bottom)
                    }
                }
                Touches(onChange: update)
            }
            .clipped()
            Text(t("An iPhone can follow five fingers at once.", "Een iPhone kan vijf vingers tegelijk volgen.", "Un iPhone peut suivre cinq doigts à la fois."))
                .font(.footnote).foregroundStyle(.secondary).padding(8)
        }
        .navigationTitle(t("Finger picker", "Vingerkiezer", "Doigt au hasard")).navigationBarTitleDisplayMode(.inline)
        .onChange(of: mode) { picked = nil }
        .task(id: Wait(fingers: fingers.map(\.id), mode: mode)) { await count() }
    }

    private func count() async {
        countingSince = nil
        if picked == nil, fingers.count >= mode.minimum {
            countingSince = Date()
            let tick = UIImpactFeedbackGenerator(style: .light)
            for pause in Self.ticks {
                tick.impactOccurred()
                guard (try? await Task.sleep(for: .seconds(pause))) != nil else { return }
            }
            picked = Picked(fingers: fingers, numbers: mode.pick(fingers.map(\.id)), at: Date())
            countingSince = nil
            UINotificationFeedbackGenerator().notificationOccurred(.success)
        }
        if picked != nil || fingers.isEmpty {
            // The last frame has to be one after the burst.
            let left = (picked?.at ?? .distantPast).timeIntervalSinceNow + Self.burst + 0.1
            if left > 0, (try? await Task.sleep(for: .seconds(left))) == nil { return }
            still = true
        }
    }

    private func update(_ touches: [(ObjectIdentifier, CGPoint)]) {
        // The first new finger after a result starts the next round.
        if fingers.isEmpty, !touches.isEmpty { picked = nil }
        if picked == nil { still = false }
        var next: [Finger] = []
        for (id, at) in touches {
            let before = fingers.first { $0.id == id }
            let used = fingers.filter { $0.id != id }.map(\.color) + next.map(\.color)
            let color = before?.color ?? Self.colors.indices.first { !used.contains($0) } ?? 0
            next.append(Finger(id: id, at: at, color: color, since: before?.since ?? Date()))
        }
        fingers = next
    }

    // MARK: Drawing. GamesScreen.kt draws the same.

    /// From 0 to 1 while `time` runs to `length`, quick at first.
    private func ease(_ time: Double, _ length: Double) -> Double { 1 - pow(1 - min(max(time / length, 0), 1), 3) }

    private func circle(_ at: CGPoint, _ radius: Double) -> Path {
        Path(ellipseIn: CGRect(x: at.x - radius, y: at.y - radius, width: radius * 2, height: radius * 2))
    }

    /// The colour `first`, moved towards `second`.
    private func blend(_ first: Int, _ second: Int, _ part: Double) -> Color {
        func mix(_ shift: Int) -> Double { (Double(first >> shift & 255) * (1 - part) + Double(second >> shift & 255) * part) / 255 }
        return Color(red: mix(16), green: mix(8), blue: mix(0))
    }

    private func draw(_ context: inout GraphicsContext, _ size: CGSize, _ now: Date) {
        if let picked {
            drawResult(&context, size, now, picked)
        } else {
            let progress = countingSince.map { min(max(now.timeIntervalSince($0) / Self.pickAfter, 0), 1) } ?? 0
            for finger in fingers { drawWaiting(&context, finger, now, progress) }
        }
    }

    /// A finger that waits: it pops up, sends out waves and beats faster while its ring fills up.
    private func drawWaiting(_ context: inout GraphicsContext, _ finger: Finger, _ now: Date, _ progress: Double) {
        let color = Color(hex: Self.colors[finger.color])
        let age = max(now.timeIntervalSince(finger.since), 0)
        let grow = ease(age, 0.3)
        // The square makes the beat speed up towards the end.
        let beat = 1 + (0.04 + 0.10 * progress) * sin(age / 0.16 + 28 * progress * progress)
        let shake = 5 * max((progress - 0.6) / 0.4, 0)
        let at = CGPoint(x: finger.at.x + shake * sin(age / 0.013), y: finger.at.y + shake * cos(age / 0.011))
        let wave = age.truncatingRemainder(dividingBy: 1.2) / 1.2
        context.stroke(circle(at, (50 + 60 * wave) * grow), with: .color(color.opacity(0.5 * (1 - wave))), lineWidth: 3)
        context.fill(circle(at, 44 * grow * beat), with: .color(color))
        context.stroke(circle(at, 62 * grow), with: .color(color.opacity(0.35)), lineWidth: 8)
        if progress > 0 {
            var ring = Path()
            ring.addArc(center: at, radius: 62 * grow, startAngle: .degrees(-90), endAngle: .degrees(-90 + 360 * progress), clockwise: false)
            context.stroke(ring, with: .color(.white), style: StrokeStyle(lineWidth: 8, lineCap: .round))
        }
    }

    private func drawResult(_ context: inout GraphicsContext, _ size: CGSize, _ now: Date, _ picked: Picked) {
        let time = now.timeIntervalSince(picked.at)
        let burst = ease(time, Self.burst)
        // Whoever isn't picked shrinks away.
        for finger in picked.fingers where picked.numbers[finger.id] == nil {
            context.fill(circle(finger.at, 44 * (1 - ease(time, 0.35))), with: .color(Color(hex: Self.colors[finger.color])))
        }
        for finger in picked.fingers {
            guard let number = picked.numbers[finger.id] else { continue }
            let own = Self.colors[finger.color]
            let color = mode.teams > 0 ? blend(own, Self.colors[number], burst) : Color(hex: own)
            let alone = mode == .one
            // One winner's colour floods the screen.
            if alone { context.fill(circle(finger.at, max(size.width, size.height) * 1.3 * burst), with: .color(color)) }
            let spark = alone ? Color.white : color
            if burst < 1 {
                for index in 0..<12 {
                    let angle = Double(index) * .pi / 6, far = 60 + 110 * burst
                    context.fill(circle(CGPoint(x: finger.at.x + cos(angle) * far, y: finger.at.y + sin(angle) * far), 7 * (1 - burst / 2)), with: .color(spark.opacity(1 - burst)))
                }
            }
            // Grows past its size first and then settles.
            let pop = 1 + 0.35 * sin(burst * .pi)
            context.fill(circle(finger.at, 52 * pop), with: .color(spark))
            context.stroke(circle(finger.at, 74 * pop), with: .color(spark), lineWidth: 8)
            if !alone {
                // Above the finger, which covers the circle itself.
                let label = Text(mode.teams > 0 ? ["A", "B", "C"][number] : "\(number)").font(.system(size: 44, weight: .bold)).foregroundStyle(.white.opacity(burst))
                context.draw(label, at: CGPoint(x: finger.at.x, y: finger.at.y > 130 ? finger.at.y - 105 : finger.at.y + 105))
            }
        }
    }
}

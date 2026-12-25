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

struct PickerView: View {
    @State private var mode = PickMode.one
    @State private var fingers: [Finger] = []
    /// The fingers at the moment of picking, so that the result stays after they are lifted.
    @State private var picked: [(finger: Finger, number: Int)]?

    private static let colors = [0xD23850, 0x3B66E0, 0x16A34A, 0xDB2777, 0x0D9488, 0x9333EA, 0x64748B, 0x0284C7].map { Color(hex: $0) }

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
                if let picked { result(picked) } else { ForEach(fingers) { circle($0.at, Self.colors[$0.color], 88) } }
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
        .task(id: Wait(fingers: fingers.map(\.id), mode: mode)) {
            guard picked == nil, fingers.count >= mode.minimum, (try? await Task.sleep(for: .seconds(2.5))) != nil else { return }
            let numbers = mode.pick(fingers.map(\.id))
            picked = fingers.compactMap { finger in numbers[finger.id].map { (finger: finger, number: $0) } }
        }
        .sensoryFeedback(.success, trigger: picked != nil) { _, chosen in chosen }
    }

    private func update(_ touches: [(ObjectIdentifier, CGPoint)]) {
        // The first new finger after a result starts the next round.
        if fingers.isEmpty, !touches.isEmpty { picked = nil }
        var next: [Finger] = []
        for (id, at) in touches {
            let used = fingers.filter { $0.id != id }.map(\.color) + next.map(\.color)
            let color = fingers.first { $0.id == id }?.color ?? Self.colors.indices.first { !used.contains($0) } ?? 0
            next.append(Finger(id: id, at: at, color: color))
        }
        fingers = next
    }

    private func circle(_ at: CGPoint, _ color: Color, _ size: CGFloat) -> some View {
        Circle().fill(color).frame(width: size, height: size).padding(14)
            .overlay { Circle().stroke(color, lineWidth: 6) }.position(at)
    }

    @ViewBuilder
    private func result(_ picked: [(finger: Finger, number: Int)]) -> some View {
        if mode == .one, let one = picked.first { Self.colors[one.finger.color].opacity(0.35) }
        ForEach(picked, id: \.finger.id) { finger, number in
            circle(finger.at, Self.colors[mode.teams > 0 ? number : finger.color], 110)
            if mode != .one {
                // Above the finger, which covers the circle itself.
                Text(mode.teams > 0 ? ["A", "B", "C"][number] : "\(number)").font(.system(size: 44, weight: .bold)).foregroundStyle(.white)
                    .position(x: finger.at.x, y: finger.at.y > 130 ? finger.at.y - 105 : finger.at.y + 105)
            }
        }
    }
}

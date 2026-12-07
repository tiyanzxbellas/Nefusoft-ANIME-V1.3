import SwiftUI

extension Color {
    static let nBg = Color(red: 10/255, green: 10/255, blue: 12/255)
    static let nCard = Color(red: 22/255, green: 22/255, blue: 26/255)
    static let nGold = Color(red: 246/255, green: 207/255, blue: 128/255)
}

struct BadgeView: View {
    let text: String
    var body: some View {
        if !text.isEmpty {
            Text(text.uppercased()).font(.system(size: 9, weight: .black)).foregroundColor(.nGold)
                .padding(.horizontal, 6).padding(.vertical, 2).background(Color.black.opacity(0.85)).cornerRadius(4)
        }
    }
}

struct RemoteImage: View {
    let url: String
    var body: some View {
        AsyncImage(url: URL(string: url)) { phase in
            switch phase {
            case .success(let img): img.resizable().scaledToFill()
            default: Color.nCard
            }
        }
    }
}

struct CoverCard: View {
    let title: String, img: String, badge: String, sub: String
    var body: some View {
        VStack(alignment: .leading, spacing: 5) {
            Color.nCard.aspectRatio(2/3, contentMode: .fit)
                .overlay(RemoteImage(url: img))
                .clipShape(RoundedRectangle(cornerRadius: 12))
                .overlay(alignment: .topLeading) { BadgeView(text: badge).padding(6) }
            Text(title).font(.system(size: 11, weight: .bold)).foregroundColor(.white.opacity(0.9)).lineLimit(2).multilineTextAlignment(.leading)
            if !sub.isEmpty { Text(sub).font(.system(size: 10)).foregroundColor(.nGold).lineLimit(1) }
        }
    }
}

struct SectionTitle: View {
    let title: String
    var subtitle: String? = nil
    var body: some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(title).font(.system(size: 18, weight: .black)).foregroundColor(.white)
            if let s = subtitle { Text(s).font(.system(size: 11)).foregroundColor(.white.opacity(0.5)) }
        }
    }
}

struct EmptyState: View {
    let text: String
    var body: some View { Text(text).bold().foregroundColor(.white.opacity(0.5)).frame(maxWidth: .infinity, minHeight: 200).multilineTextAlignment(.center).padding() }
}

struct GoldButtonStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label.font(.system(size: 13, weight: .black)).foregroundColor(.black)
            .padding(.horizontal, 20).padding(.vertical, 10).background(Color.nGold).cornerRadius(8).opacity(configuration.isPressed ? 0.7 : 1)
    }
}

let gridColumns = [GridItem(.adaptive(minimum: 104), spacing: 10)]

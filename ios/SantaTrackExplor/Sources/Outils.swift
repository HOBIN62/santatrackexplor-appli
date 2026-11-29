import SwiftUI
import UIKit

/// Images reprises de l'appli Android (dossier Ressources/Images).
enum Img {
    private static var cache: [String: UIImage] = [:]

    static func ui(_ nom: String) -> UIImage {
        if let i = cache[nom] { return i }
        for (suffixe, echelle) in [("@3x", CGFloat(3)), ("", CGFloat(1))] {
            for ext in ["webp", "png"] {
                if let url = Bundle.main.url(forResource: nom + suffixe, withExtension: ext),
                   let data = try? Data(contentsOf: url),
                   let i = UIImage(data: data, scale: echelle) {
                    cache[nom] = i
                    return i
                }
            }
        }
        return UIImage()
    }

    static func i(_ nom: String) -> Image { Image(uiImage: ui(nom)) }
}

extension Color {
    init(hex: UInt32, alpha: Double = 1) {
        self.init(.sRGB,
                  red: Double((hex >> 16) & 0xff) / 255,
                  green: Double((hex >> 8) & 0xff) / 255,
                  blue: Double(hex & 0xff) / 255,
                  opacity: alpha)
    }
}

/// Couleurs de l'appli Android (values/colors.xml).
enum Couleur {
    static let villageFond = Color(hex: 0x585FE8)
    static let trackerPrimary = Color(hex: 0x16CC82)
    static let trackerPrimaryDark = Color(hex: 0x109F65)
    static let trackerAccent = Color(hex: 0x87D745)
    static let destination = Color(hex: 0x139538)
    static let filtreDestination = Color(hex: 0x138E61, alpha: 0xB2 / 255.0)
    static let film = Color(hex: 0xFF5722)
    static let dashboardTexte = Color(hex: 0x9AFFB4)
    static let bleuFonce = Color(hex: 0x283593)
}

enum Police {
    static func lobster(_ taille: CGFloat) -> Font { .custom("Lobster-Regular", size: taille) }
}

/// Grand titre penché en Lobster (style BigVerbText.Rotated d'Android).
struct GrandVerbe: View {
    let texte: String
    var taille: CGFloat = 60
    var body: some View {
        Text(texte)
            .font(Police.lobster(taille))
            .foregroundColor(.white)
            .multilineTextAlignment(.center)
            .lineSpacing(-taille * 0.3)
            .shadow(color: Color.black.opacity(0x44 / 255.0), radius: 0.5, x: 3.3, y: 3.3)
            .rotationEffect(.degrees(-10))
            .padding(20)
    }
}

enum Format {
    static let paris = TimeZone(identifier: "Europe/Paris")!

    /// « 1,234,567 » comme l'appli Android.
    static func nombre(_ n: Int64) -> String {
        let f = NumberFormatter()
        f.numberStyle = .decimal
        f.locale = Locale(identifier: "en_US")
        return f.string(from: NSNumber(value: n)) ?? "\(n)"
    }

    /// Compte à rebours « 1:02:03 » ou « 02:03 ».
    static func rebours(_ ms: Int64) -> String {
        let t = max(0, ms)
        let h = (t / 3_600_000) % 24, m = (t / 60_000) % 60, s = (t / 1000) % 60
        return h > 0 ? String(format: "%d:%02d:%02d", h, m, s) : String(format: "%02d:%02d", m, s)
    }

    /// Heure locale du téléphone « 23:05 ».
    static func heure(_ ms: Int64) -> String {
        let f = DateFormatter()
        f.locale = Locale(identifier: "fr_FR")
        f.dateFormat = "HH:mm"
        return f.string(from: Date(timeIntervalSince1970: Double(ms) / 1000))
    }

    static func dateAdmin(_ ms: Int64) -> String {
        let f = DateFormatter()
        f.locale = Locale(identifier: "fr_FR")
        f.timeZone = paris
        f.dateFormat = "EEE d MMM HH:mm:ss"
        return f.string(from: Date(timeIntervalSince1970: Double(ms) / 1000))
    }
}

/// Attribution HTML (« <a href="…">Photo : Auteur (licence)</a> ») -> texte + lien.
func attribution(_ html: String) -> (texte: String, lien: URL?) {
    var texte = html.replacingOccurrences(of: "<[^>]+>", with: "", options: .regularExpression)
    for (e, c) in [("&amp;", "&"), ("&quot;", "\""), ("&#39;", "'"), ("&#x27;", "'"), ("&lt;", "<"), ("&gt;", ">")] {
        texte = texte.replacingOccurrences(of: e, with: c)
    }
    var lien: URL? = nil
    if let r = html.range(of: "href=\"([^\"]+)\"", options: .regularExpression) {
        let h = String(html[r]).dropFirst(6).dropLast(1).replacingOccurrences(of: "&amp;", with: "&")
        lien = URL(string: h)
    }
    return (texte.trimmingCharacters(in: .whitespaces), lien)
}

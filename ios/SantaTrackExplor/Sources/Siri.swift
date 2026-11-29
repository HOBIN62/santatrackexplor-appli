import AppIntents
import SwiftUI

// MARK: - Siri : « Où est le père Noël ? »

/// Réponse de Siri, calculée avec le même itinéraire et la même horloge que le suivi.
struct ReponseSiri {
    let phrase: String
    let titre: String        // ligne courte pour la petite vue affichée par Siri
    let ville: String
    let image: String
    let delai: String?       // « dans 3 minutes » (calculé avec l'horloge du suivi, donc juste aussi en mode admin)

    static func maintenant() -> ReponseSiri {
        let it = Itineraire.partage
        it.charger()
        let t = Horloge.maintenant()
        guard let e = it.etat(t) else {
            let d = Horloge.decollage() - t
            return ReponseSiri(phrase: "Le père Noël se prépare au pôle Nord. Il décolle dans \(duree(d)).",
                               titre: "Décollage", ville: "Pôle Nord", image: "avatar_santa",
                               delai: "dans " + duree(d))
        }
        let lieu = e.cible.region.isEmpty ? e.cible.ville : "\(e.cible.ville), \(e.cible.region)"
        switch e.phase {
        case .avant:
            return ReponseSiri(phrase: "Le père Noël se prépare au pôle Nord avec les lutins. Il décolle dans \(duree(e.rebours)).",
                               titre: "Décollage", ville: "Pôle Nord", image: "avatar_santa",
                               delai: "dans " + duree(e.rebours))
        case .vol:
            return ReponseSiri(phrase: "Le père Noël vole vers \(lieu) ! Il y sera dans \(duree(e.rebours)). Il a déjà distribué \(cadeaux(e.cadeaux)).",
                               titre: "En route vers", ville: e.cible.ville, image: "santa_e",
                               delai: "arrive dans " + duree(e.rebours))
        case .escale:
            return ReponseSiri(phrase: "Le père Noël est à \(lieu) ! Il distribue les cadeaux et repart dans \(duree(e.rebours)).",
                               titre: "En ce moment à", ville: e.cible.ville, image: "marker_santa_presents1",
                               delai: "repart dans " + duree(e.rebours))
        case .fini:
            return ReponseSiri(phrase: "Le père Noël est rentré au pôle Nord après avoir distribué \(cadeaux(e.cadeaux)). Rendez-vous l'année prochaine !",
                               titre: "De retour au", ville: "Pôle Nord", image: "avatar_santa", delai: nil)
        }
    }

    /// Durée lisible à voix haute : « 3 minutes », « 2 heures et 5 minutes », « 40 jours ».
    static func duree(_ ms: Int64) -> String {
        let s = max(0, ms / 1000)
        if s < 60 { return "moins d'une minute" }
        let min = s / 60, h = min / 60, j = h / 24
        func pl(_ n: Int64, _ mot: String) -> String { "\(n) \(mot)\(n > 1 ? "s" : "")" }
        if j >= 2 { return pl(j, "jour") }
        if h >= 1 {
            let m = min % 60
            return m == 0 ? pl(h, "heure") : pl(h, "heure") + " et " + pl(m, "minute")
        }
        return pl(min, "minute")
    }

    /// Nombre de cadeaux arrondi, plus facile à dire : « 4,2 milliards de cadeaux ».
    static func cadeaux(_ n: Int64) -> String {
        let f = NumberFormatter()
        f.locale = Locale(identifier: "fr_FR")
        f.maximumFractionDigits = 1
        f.minimumFractionDigits = 0
        if n >= 1_000_000_000 {
            let v = Double(n) / 1e9
            return "\(f.string(from: NSNumber(value: v)) ?? "") milliard\(v >= 2 ? "s" : "") de cadeaux"
        }
        if n >= 1_000_000 {
            let v = Double(n) / 1e6
            return "\(f.string(from: NSNumber(value: v)) ?? "") million\(v >= 2 ? "s" : "") de cadeaux"
        }
        return "\(Format.nombre(n)) cadeaux"
    }
}

@available(iOS 16.0, *)
struct OuEstLePereNoel: AppIntent {
    static var title: LocalizedStringResource = "Où est le père Noël ?"
    static var description = IntentDescription("Dit où se trouve le père Noël et quand il arrive à sa prochaine étape.")
    static var openAppWhenRun = false

    @MainActor
    func perform() async throws -> some IntentResult & ProvidesDialog & ShowsSnippetView {
        let r = ReponseSiri.maintenant()
        return .result(dialog: IntentDialog(stringLiteral: r.phrase), view: VueSiri(r: r))
    }
}

@available(iOS 16.0, *)
struct OuvrirLeSuivi: AppIntent {
    static var title: LocalizedStringResource = "Suivre le père Noël"
    static var description = IntentDescription("Ouvre la carte du père Noël.")
    static var openAppWhenRun = true

    @MainActor
    func perform() async throws -> some IntentResult {
        UserDefaults.standard.set(true, forKey: DemandeSuivi.cle)
        NotificationCenter.default.post(name: DemandeSuivi.notification, object: nil)
        return .result()
    }
}

/// Demande d'ouverture du suivi venue de Siri (traitée par l'appli dès qu'elle est au premier plan).
enum DemandeSuivi {
    static let cle = "siriOuvrirSuivi"
    static let notification = Notification.Name("SiriOuvrirSuivi")
    static func consommer() -> Bool {
        let d = UserDefaults.standard
        guard d.bool(forKey: cle) else { return false }
        d.set(false, forKey: cle)
        return true
    }
}

@available(iOS 16.0, *)
struct RaccourcisPereNoel: AppShortcutsProvider {
    static var appShortcuts: [AppShortcut] {
        AppShortcut(intent: OuEstLePereNoel(), phrases: [
            "Où est le père Noël dans \(.applicationName)",
            "Où est le père Noël sur \(.applicationName)",
            "Où est le père Noël avec \(.applicationName)",
            "\(.applicationName) où est le père Noël",
            "Où en est le père Noël dans \(.applicationName)",
        ])
        AppShortcut(intent: OuvrirLeSuivi(), phrases: [
            "Suivre le père Noël avec \(.applicationName)",
            "Suivre le père Noël dans \(.applicationName)",
            "Ouvre la carte du père Noël dans \(.applicationName)",
        ])
    }
}

/// Petite vue affichée par Siri sous sa réponse.
struct VueSiri: View {
    let r: ReponseSiri
    var body: some View {
        HStack(spacing: 14) {
            Img.i(r.image).resizable().scaledToFit().frame(width: 64, height: 64)
            VStack(alignment: .leading, spacing: 2) {
                Text(r.titre.uppercased()).font(.system(size: 12, weight: .bold)).foregroundColor(.white.opacity(0.85))
                Text(r.ville).font(.system(size: 22, weight: .bold)).foregroundColor(.white).lineLimit(1)
                    .minimumScaleFactor(0.6)
                if let d = r.delai {
                    Text(d).font(.system(size: 15, weight: .semibold))
                        .foregroundColor(Couleur.dashboardTexte)
                }
            }
            Spacer(minLength: 0)
        }
        .padding(16)
        .background(Couleur.trackerPrimary)
    }
}

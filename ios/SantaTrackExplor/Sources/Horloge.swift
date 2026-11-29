import Foundation

/// Horloge de l'appli, comme AdminClock sur Android : heure réelle, ou heure simulée par l'admin.
enum Horloge {
    /// Départ de l'itinéraire Google d'origine (24/12/2017 10:00 UTC).
    static let origineMs: Int64 = 1_514_109_600_000
    /// Durée de la tournée : 25 heures.
    static let dureeMs: Int64 = 25 * 3600 * 1000

    private static let d = UserDefaults.standard
    private static let kActif = "adm_actif", kAncre = "adm_ancre", kCible = "adm_cible", kVitesse = "adm_vitesse"

    static var actif: Bool { d.bool(forKey: kActif) }
    static var vitesse: Double { let v = d.double(forKey: kVitesse); return v > 0 ? v : 1 }

    static func reel() -> Int64 { Int64(Date().timeIntervalSince1970 * 1000) }

    /// Heure utilisée par toute l'appli.
    static func maintenant() -> Int64 {
        guard actif else { return reel() }
        let ancre = Int64(d.double(forKey: kAncre)), cible = Int64(d.double(forKey: kCible))
        return cible + Int64(Double(reel() - ancre) * vitesse)
    }

    static func regler(cible: Int64, vitesse: Double) {
        d.set(true, forKey: kActif)
        d.set(Double(reel()), forKey: kAncre)
        d.set(Double(cible), forKey: kCible)
        d.set(vitesse > 0 ? vitesse : 1, forKey: kVitesse)
    }

    static func effacer() { d.set(false, forKey: kActif) }

    private static func decollageAnnee(_ an: Int) -> Int64 {
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = Format.paris
        let date = cal.date(from: DateComponents(year: an, month: 12, day: 24, hour: 11))!
        return Int64(date.timeIntervalSince1970 * 1000)
    }

    /// Départ de la tournée (24 décembre 11 h, heure de Paris) de cette année, ou de l'an prochain.
    static func decollage() -> Int64 {
        let r = reel()
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = Format.paris
        var an = cal.component(.year, from: Date(timeIntervalSince1970: Double(r) / 1000))
        if r > decollageAnnee(an) + dureeMs + 6 * 3600 * 1000 { an += 1 }
        return decollageAnnee(an)
    }

    static func atterrissage() -> Int64 { decollage() + dureeMs }

    /// Décalage à ajouter aux horaires de l'itinéraire 2017.
    static func decalage() -> Int64 { decollage() - origineMs }
}

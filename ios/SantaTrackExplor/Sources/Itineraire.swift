import Foundation
import CoreLocation

struct Escale: Identifiable {
    let id: String
    let arrivee: Int64
    let depart: Int64
    let cadeaux: Int64
    let ville: String
    let region: String
    let lat: Double
    let lng: Double
    let tempC: Double?
    let photo: String?
    let credit: String?
    var streetView: String? = nil      // identifiant du panorama Street View
    var streetViewCap: Double = 0
    var coord: CLLocationCoordinate2D { CLLocationCoordinate2D(latitude: lat, longitude: lng) }
}

enum TypeFil { case message, anecdote, image, video }

struct EntreeFil: Identifiable {
    let id: Int
    let temps: Int64
    let type: TypeFil
    let contenu: String
}

/// Une fiche du fil (comme les « cards » de l'appli Android).
enum Fiche: Identifiable {
    case escale(Escale)
    case fil(EntreeFil)
    var id: String {
        switch self {
        case .escale(let e): return "e-" + e.id
        case .fil(let f): return "f-\(f.id)"
        }
    }
    var temps: Int64 {
        switch self {
        case .escale(let e): return e.arrivee
        case .fil(let f): return f.temps
        }
    }
}

/// Où en est le père Noël à un instant donné.
struct EtatPereNoel {
    enum Phase { case avant, vol, escale, fini }
    let phase: Phase
    let position: CLLocationCoordinate2D
    let cap: Double                 // en degrés, pour le traîneau
    let cible: Escale               // destination suivante (vol) ou escale actuelle
    let indexCible: Int
    let cadeaux: Int64
    let rebours: Int64              // arrivée ou départ dans…
}

final class Itineraire {
    static let partage = Itineraire()

    private(set) var escales: [Escale] = []
    private(set) var fil: [EntreeFil] = []
    private var decalageCharge: Int64 = .min

    private init() { charger() }

    /// Recharge si l'année de la tournée a changé.
    func charger() {
        let dec = Horloge.decalage()
        if dec == decalageCharge { return }
        guard let url = Bundle.main.url(forResource: "santa_route", withExtension: "json"),
              let data = try? Data(contentsOf: url),
              let json = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else { return }
        let dests = json["destinations"] as? [[String: Any]] ?? []
        escales = dests.map { x in
            let loc = x["location"] as? [String: Any] ?? [:]
            let det = x["details"] as? [String: Any] ?? [:]
            let meteo = det["weather"] as? [String: Any]
            let photo = (det["photos"] as? [[String: Any]])?.first
            let sv = det["streetView"] as? [String: Any]
            let arr = (x["arrival"] as? NSNumber)?.int64Value ?? 0
            let dep = (x["departure"] as? NSNumber)?.int64Value ?? 0
            return Escale(id: x["id"] as? String ?? UUID().uuidString,
                          arrivee: arr > 0 ? arr + dec : arr,
                          depart: dep > 0 ? dep + dec : dep,
                          cadeaux: (x["presentsDelivered"] as? NSNumber)?.int64Value ?? 0,
                          ville: x["city"] as? String ?? "",
                          region: x["region"] as? String ?? "",
                          lat: (loc["lat"] as? NSNumber)?.doubleValue ?? 0,
                          lng: (loc["lng"] as? NSNumber)?.doubleValue ?? 0,
                          tempC: (meteo?["tempC"] as? NSNumber)?.doubleValue,
                          photo: photo?["url"] as? String,
                          credit: photo?["attributionHtml"] as? String,
                          streetView: (sv?["id"] as? String).flatMap { $0.isEmpty ? nil : $0 },
                          streetViewCap: (sv?["heading"] as? NSNumber)?.doubleValue ?? 0)
        }
        var f: [EntreeFil] = []
        for (i, s) in (json["stream"] as? [[String: Any]] ?? []).enumerated() {
            let t = ((s["timestamp"] as? NSNumber)?.int64Value ?? 0) + dec
            if let v = s["status"] as? String { f.append(EntreeFil(id: i, temps: t, type: .message, contenu: v)) }
            else if let v = s["didyouknow"] as? String { f.append(EntreeFil(id: i, temps: t, type: .anecdote, contenu: v)) }
            else if let v = s["imageUrl"] as? String { f.append(EntreeFil(id: i, temps: t, type: .image, contenu: v)) }
            else if let v = s["youtubeId"] as? String { f.append(EntreeFil(id: i, temps: t, type: .video, contenu: v)) }
        }
        fil = f.sorted { $0.temps < $1.temps }
        decalageCharge = dec
    }

    /// Calcul identique à l'appli Android (TrackerViewModel / SantaMarker).
    func etat(_ t: Int64) -> EtatPereNoel? {
        let n = escales.count
        guard n >= 2 else { return nil }
        let premier = escales[0]
        if t < premier.depart {
            return EtatPereNoel(phase: .avant, position: premier.coord, cap: 180, cible: escales[1], indexCible: 1,
                                cadeaux: 0, rebours: premier.depart - t)
        }
        let dernier = escales[n - 1]
        if t >= dernier.arrivee {
            return EtatPereNoel(phase: .fini, position: dernier.coord, cap: 180, cible: dernier, indexCible: n - 1,
                                cadeaux: dernier.cadeaux, rebours: 0)
        }
        // première escale pas encore quittée
        var lo = 1, hi = n - 1
        while lo < hi {
            let m = (lo + hi) / 2
            if escales[m].depart <= t { lo = m + 1 } else { hi = m }
        }
        let k = lo
        let cible = escales[k], prec = escales[k - 1]
        if t < cible.arrivee {
            let f = Double(t - prec.depart) / Double(max(1, cible.arrivee - prec.depart))
            let pos = Geo.interpoler(prec.coord, cible.coord, f)
            let fin = Double(prec.cadeaux) + Double(cible.cadeaux - prec.cadeaux) * 0.3
            let c = Double(prec.cadeaux) + (fin - Double(prec.cadeaux)) * f
            return EtatPereNoel(phase: .vol, position: pos, cap: Geo.cap(pos, cible.coord), cible: cible, indexCible: k,
                                cadeaux: Int64(c), rebours: cible.arrivee - t)
        }
        let debut = Double(prec.cadeaux) + Double(cible.cadeaux - prec.cadeaux) * 0.3
        let g = Double(t - cible.arrivee) / Double(max(1, cible.depart - cible.arrivee))
        let c = debut + (Double(cible.cadeaux) - debut) * min(1, g)
        return EtatPereNoel(phase: .escale, position: cible.coord, cap: 180, cible: cible, indexCible: k,
                            cadeaux: Int64(c), rebours: cible.depart - t)
    }

    /// Fiches à afficher, de la plus récente à la plus ancienne.
    func fiches(_ t: Int64, etat: EtatPereNoel) -> [Fiche] {
        var res: [Fiche] = []
        let fin = etat.phase == .fini ? escales.count - 1 : etat.indexCible
        if etat.phase != .avant {
            for i in 1...max(1, fin) where i < escales.count { res.append(.escale(escales[i])) }
        }
        for f in fil where f.temps < t { res.append(.fil(f)) }
        return res.sorted { a, b in
            // l'escale « en route » a une arrivée future : elle reste en tête comme sur Android
            a.temps > b.temps
        }
    }
}

enum Geo {
    static let rad = Double.pi / 180

    static func interpoler(_ a: CLLocationCoordinate2D, _ b: CLLocationCoordinate2D, _ f: Double) -> CLLocationCoordinate2D {
        let la1 = a.latitude * rad, lo1 = a.longitude * rad, la2 = b.latitude * rad, lo2 = b.longitude * rad
        let d = 2 * asin(sqrt(pow(sin((la1 - la2) / 2), 2) + cos(la1) * cos(la2) * pow(sin((lo1 - lo2) / 2), 2)))
        if d < 1e-9 { return a }
        let A = sin((1 - f) * d) / sin(d), B = sin(f * d) / sin(d)
        let x = A * cos(la1) * cos(lo1) + B * cos(la2) * cos(lo2)
        let y = A * cos(la1) * sin(lo1) + B * cos(la2) * sin(lo2)
        let z = A * sin(la1) + B * sin(la2)
        return CLLocationCoordinate2D(latitude: atan2(z, sqrt(x * x + y * y)) / rad, longitude: atan2(y, x) / rad)
    }

    static func cap(_ a: CLLocationCoordinate2D, _ b: CLLocationCoordinate2D) -> Double {
        let la1 = a.latitude * rad, la2 = b.latitude * rad, dl = (b.longitude - a.longitude) * rad
        let y = sin(dl) * cos(la2)
        let x = cos(la1) * sin(la2) - sin(la1) * cos(la2) * cos(dl)
        return (atan2(y, x) / rad + 360).truncatingRemainder(dividingBy: 360)
    }

    /// Points le long du grand cercle, pour le tracé.
    static func arc(_ a: CLLocationCoordinate2D, _ b: CLLocationCoordinate2D, _ n: Int = 24) -> [CLLocationCoordinate2D] {
        var pts: [CLLocationCoordinate2D] = []
        var prec: Double? = nil
        for k in 0...n {
            var p = interpoler(a, b, Double(k) / Double(n))
            if let q = prec {
                var lo = p.longitude
                while lo - q > 180 { lo -= 360 }
                while lo - q < -180 { lo += 360 }
                p.longitude = lo
            }
            prec = p.longitude
            pts.append(p)
        }
        return pts
    }
}

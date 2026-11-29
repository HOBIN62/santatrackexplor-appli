import SwiftUI
import CryptoKit

/// Espace admin caché (appui long sur le logo), comme AdminActivity sur Android.
struct AdminView: View {
    @EnvironmentObject var app: AppEtat
    @Environment(\.dismiss) private var fermer
    @State private var pin = ""
    @State private var ouvert = false
    @State private var erreur = false
    @State private var vitesse: Double = 1
    @State private var tic = 0
    private let minuteur = Timer.publish(every: 1, on: .main, in: .common).autoconnect()

    /// SHA-256 du code PIN, remplacée à la compilation par le secret GitHub ADMIN_PIN (voir ios.yml).
    private let empreinte = "EMPREINTE_PIN_ADMIN"

    var body: some View {
        NavigationView {
            Group { if ouvert { panneau } else { saisie } }
                .navigationTitle(ouvert ? "SantaTrackExplor · admin" : "Espace admin")
                .navigationBarTitleDisplayMode(.inline)
                .toolbar { ToolbarItem(placement: .cancellationAction) { Button("Fermer") { fermer() } } }
        }
        .onAppear { vitesse = Horloge.actif ? Horloge.vitesse : 1 }
    }

    private var saisie: some View {
        Form {
            SecureField("Code PIN", text: $pin)
                .keyboardType(.numberPad)
            if erreur { Text("Code incorrect").foregroundColor(.red) }
            Button("Entrer") {
                let h = SHA256.hash(data: Data(pin.utf8)).map { String(format: "%02x", $0) }.joined()
                if h == empreinte { ouvert = true } else { erreur = true; pin = "" }
            }
        }
    }

    private var panneau: some View {
        Form {
            Section {
                Text(etatTexte).font(.system(size: 14, design: .monospaced)).id(tic)
            }
            Section("Vitesse du temps") {
                Picker("Vitesse", selection: $vitesse) {
                    ForEach([1.0, 10, 60, 300], id: \.self) { Text("×\(Int($0))").tag($0) }
                }
                .pickerStyle(.segmented)
            }
            Section("Aller à un moment de la tournée") {
                bouton("Lancer la tournée maintenant") { Horloge.decollage() - 5000 }
                bouton("1 heure avant le départ") { Horloge.decollage() - 3_600_000 }
                bouton("Au-dessus de Paris") { arrivee("Paris") }
                bouton("Au-dessus de New York") { arrivee("New York") }
                bouton("Milieu de la tournée") { Horloge.decollage() + Horloge.dureeMs / 2 }
                bouton("Retour au pôle Nord (fin)") { Horloge.atterrissage() - 120_000 }
                bouton("Après la tournée") { Horloge.atterrissage() + 3_600_000 }
                Button("Revenir à l'heure réelle") {
                    Horloge.effacer()
                    app.heureChangee()
                    app.toast("Heure réelle rétablie")
                    fermer()
                }
            }
            Section {
                Text("Itinéraire officiel Google inclus dans l'appli (366 escales), recalé chaque année : départ le 24 décembre à 11 h (Paris), retour le 25 à 12 h.")
                    .font(.footnote).foregroundColor(.secondary)
            }
        }
        .onReceive(minuteur) { _ in tic += 1 }
    }

    private func bouton(_ titre: String, _ cible: @escaping () -> Int64?) -> some View {
        Button(titre) {
            guard let t = cible() else { app.toast("Ville introuvable"); return }
            Horloge.regler(cible: t, vitesse: vitesse)
            app.heureChangee()
            app.toast("Heure simulée : \(Format.dateAdmin(t)) (×\(Int(vitesse)))")
            fermer()
        }
    }

    private func arrivee(_ ville: String) -> Int64? {
        Itineraire.partage.charger()
        return Itineraire.partage.escales.first { $0.ville.caseInsensitiveCompare(ville) == .orderedSame }
            .map { $0.arrivee - 60_000 }
    }

    private var etatTexte: String {
        var l: [String] = []
        l.append("Heure réelle : " + Format.dateAdmin(Horloge.reel()))
        if Horloge.actif {
            l.append("Heure simulée : " + Format.dateAdmin(Horloge.maintenant()) + " (×\(Int(Horloge.vitesse)))")
        } else {
            l.append("Heure simulée : non (heure réelle)")
        }
        l.append("Escales : \(Itineraire.partage.escales.count)")
        l.append("Départ : " + Format.dateAdmin(Horloge.decollage()))
        l.append("Retour : " + Format.dateAdmin(Horloge.atterrissage()))
        return l.joined(separator: "\n")
    }
}

import SwiftUI
import MapLibre

/// Données du suivi, recalculées 4 fois par seconde (TrackerViewModel).
final class SuiviModele: ObservableObject {
    @Published var etat: EtatPereNoel?
    @Published var fiches: [Fiche] = []
    @Published var suivre = true
    @Published var maintenant = Horloge.maintenant()
    private var cleFiches = ""
    private var minuteur: Timer?

    func demarrer() {
        Itineraire.partage.charger()
        maj()
        minuteur?.invalidate()
        minuteur = Timer.scheduledTimer(withTimeInterval: 0.25, repeats: true) { [weak self] _ in self?.maj() }
    }

    func arreter() { minuteur?.invalidate(); minuteur = nil }

    private func maj() {
        let t = Horloge.maintenant()
        maintenant = t
        guard let e = Itineraire.partage.etat(t) else { return }
        etat = e
        let nFil = Itineraire.partage.fil.filter { $0.temps < t }.count
        let cle = "\(e.indexCible)-\(e.phase)-\(nFil)"
        if cle != cleFiches {
            cleFiches = cle
            fiches = Itineraire.partage.fiches(t, etat: e)
        }
    }
}

/// Écran du suivi (TrackerActivity).
struct SuiviView: View {
    @EnvironmentObject var app: AppEtat
    @StateObject private var m = SuiviModele()

    var body: some View {
        GeometryReader { geo in
            ZStack(alignment: .bottom) {
                CarteSuivi(modele: m)
                    .padding(.bottom, 72)                    // card_stream_hidden_peek_height
                    .ignoresSafeArea()

                // bouton retour
                VStack {
                    HStack {
                        Button { app.suivi = false } label: {
                            // flèche « retour » de la barre d'outils Android (transparente)
                            Image(systemName: "arrow.left")
                                .font(.system(size: 22, weight: .medium))
                                .foregroundColor(Color(white: 0.2))
                                .frame(width: 48, height: 48)
                                .shadow(color: .white.opacity(0.9), radius: 2)
                        }
                        Spacer()
                    }
                    .padding(.leading, 4).padding(.top, 2)
                    Spacer()
                }

                // feuille des fiches (UIKit, glissement fluide comme sur Android)
                FeuilleFiches(modele: m, ouvrirAuDepart: app.fichesAuDepart)
                    .ignoresSafeArea()
            }
        }
        .background(Color(hex: 0xF1ECE3).ignoresSafeArea())
        .onAppear { m.demarrer() }
        .onDisappear { m.arreter() }
    }

}

/// Bouton rond vert « Suivre le père Noël » (FollowSantaButton).
struct BoutonSuivre: View {
    let action: () -> Void
    var body: some View {
        Button(action: action) {
            Img.i("follow_santa")
                .frame(width: 56, height: 56)
                .background(Circle().fill(Couleur.trackerAccent))
                .shadow(color: .black.opacity(0.3), radius: 4, y: 2)
        }
        .accessibilityLabel("Suivre le père Noël")
    }
}

/// Carte « tableau de bord » en haut de la feuille (card_dashboard).
struct Tableau: View {
    let etat: EtatPereNoel?
    let maintenant: Int64

    var body: some View {
        let e = etat
        let vol = e?.phase == .vol
        let montrerRebours = ((e?.rebours ?? 0) / 5000) % 2 == 0 && e?.phase != .fini && e?.phase != .avant
        HStack(spacing: 0) {
            ZStack(alignment: .topLeading) {
                bloc(titre: "CADEAUX DISTRIBUÉS", valeur: Format.nombre(e?.cadeaux ?? 0))
                    .opacity(montrerRebours ? 0 : 1)
                bloc(titre: vol ? "ARRIVÉE PRÉVUE DANS" : "DÉPART DANS", valeur: Format.rebours(e?.rebours ?? 0))
                    .opacity(montrerRebours ? 1 : 0)
            }
            .animation(.easeInOut(duration: 0.3), value: montrerRebours)
            .frame(maxWidth: .infinity, alignment: .leading)
            Rectangle().fill(Couleur.trackerPrimaryDark).frame(width: 1)
            bloc(titre: vol ? "DESTINATION SUIVANTE" : "POSITION ACTUELLE", valeur: lieu)
                .frame(maxWidth: .infinity, alignment: .leading)
        }
        .fixedSize(horizontal: false, vertical: true)
    }

    private var lieu: String {
        guard let e = etat else { return "" }
        if e.phase == .fini || e.phase == .avant { return "Pôle Nord" }
        return e.cible.ville
    }

    private func bloc(titre: String, valeur: String) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(titre).font(.system(size: 14, weight: .bold)).foregroundColor(.white)
                .lineLimit(2).fixedSize(horizontal: false, vertical: true)
            Text(valeur).font(.system(size: 18)).foregroundColor(Couleur.dashboardTexte)
                .lineLimit(2).minimumScaleFactor(0.6)
        }
        .padding(16)
    }
}

/// Liste des fiches, de la plus récente à la plus ancienne.
struct ListeFiches: View {
    let fiches: [Fiche]
    var defilable = true
    var body: some View {
        ScrollView(showsIndicators: false) {
            LazyVStack(spacing: 0) {
                ForEach(fiches) { f in
                    Separateur()
                    switch f {
                    case .escale(let e): FicheEscale(escale: e)
                    case .fil(let s): FicheFil(entree: s)
                    }
                }
                Color.clear.frame(height: 40)
            }
        }
        .scrollDisabled(!defilable)
    }
}

/// Séparateur en dégradé entre deux fiches (stream_separator).
struct Separateur: View {
    var body: some View {
        VStack(spacing: 0) {
            LinearGradient(colors: [Couleur.trackerPrimaryDark, Couleur.trackerPrimary], startPoint: .top, endPoint: .bottom)
                .frame(height: 6)
            LinearGradient(colors: [Couleur.trackerPrimary, Couleur.trackerPrimaryDark], startPoint: .top, endPoint: .bottom)
                .frame(height: 6.5)
        }
    }
}

private let hauteurMedia: CGFloat = 202.5   // card_media_height

/// Fiche d'une escale, avec sa photo de Noël (card_destination).
struct FicheEscale: View {
    let escale: Escale
    var body: some View {
        ZStack(alignment: .topLeading) {
            Couleur.destination
            if let p = escale.photo, let u = URL(string: p) {
                AsyncImage(url: u) { ph in
                    if let im = ph.image {
                        im.resizable().scaledToFill()
                            .frame(maxWidth: .infinity).frame(height: hauteurMedia).clipped()
                            .overlay(Couleur.filtreDestination.blendMode(.multiply))
                    }
                }
                .frame(height: hauteurMedia)
            }
            VStack(alignment: .leading, spacing: 0) {
                HStack {
                    Spacer()
                    if let c = escale.credit {
                        let a = attribution(c)
                        Group {
                            if let l = a.lien { Link(a.texte, destination: l) } else { Text(a.texte) }
                        }
                        .font(.system(size: 10)).foregroundColor(.white.opacity(0.9))
                        .lineLimit(1).padding(.horizontal, 4)
                    }
                }
                .frame(height: 16)
                Text(escale.region.uppercased())
                    .font(.system(size: 14, weight: .bold)).foregroundColor(.white)
                    .padding(.horizontal, 16).padding(.top, 8)
                Text(escale.ville)
                    .font(.system(size: 30, weight: .bold)).foregroundColor(.white)
                    .lineLimit(2).minimumScaleFactor(0.6)
                    .padding(.horizontal, 16)
                HStack(alignment: .top) {
                    VStack(alignment: .leading, spacing: 4) {
                        Text("ARRIVÉE").font(.system(size: 14, weight: .bold))
                        HStack(spacing: 4) {
                            Img.i("ic_arrival").resizable().frame(width: 20, height: 20)
                            Text(Format.heure(escale.arrivee)).font(.system(size: 18)).fixedSize()
                        }
                    }
                    .frame(width: 120, alignment: .leading)
                    if let tc = escale.tempC {
                        VStack(alignment: .leading, spacing: 4) {
                            Text("MÉTÉO").font(.system(size: 14, weight: .bold))
                            HStack(spacing: 4) {
                                Img.i("ic_weather").resizable().frame(width: 20, height: 20)
                                Text("\(Int(tc)) °C/\(Int(tc * 9 / 5 + 32)) °F").font(.system(size: 18)).lineLimit(1).minimumScaleFactor(0.7)
                            }
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                    } else {
                        Spacer().frame(maxWidth: .infinity)
                    }
                }
                .foregroundColor(.white)
                .padding(.horizontal, 16).padding(.top, 8)
                // bouton « STREET VIEW » (comme sur Android ; sa place reste réservée s'il n'y en a pas)
                Button {
                    if let id = escale.streetView, let u = Escale.lienStreetView(id, cap: escale.streetViewCap) {
                        UIApplication.shared.open(u)
                    }
                } label: {
                    Text("STREET VIEW").font(.system(size: 18)).foregroundColor(.white)
                        .padding(.horizontal, 16).frame(minHeight: 48)
                }
                .opacity(escale.streetView == nil ? 0 : 1)
                .disabled(escale.streetView == nil)
                .accessibilityHidden(escale.streetView == nil)
            }
        }
        .frame(minHeight: hauteurMedia)
        .clipped()
    }
}

/// Fiches du fil : message, anecdote, vidéo, photo (card_update, card_factoid, card_movie, card_photo).
struct FicheFil: View {
    let entree: EntreeFil
    @State private var imageKO = false

    var body: some View {
        switch entree.type {
        case .message:
            texte(titre: "MESSAGE DU PÈRE NOËL", couleurTitre: .white, avatar: "avatar_santa")
        case .anecdote:
            texte(titre: "LE SAVIEZ-VOUS ?", couleurTitre: Couleur.dashboardTexte, avatar: "avatar_natgeo",
                  sousTitre: "Informations culturelles sur le monde, fournies par National Geographic Bee")
        case .video:
            ZStack(alignment: .topTrailing) {
                Couleur.film
                AsyncImage(url: URL(string: "https://img.youtube.com/vi/\(entree.contenu)/hqdefault.jpg")) { ph in
                    ph.image?.resizable().scaledToFill()
                }
                .frame(maxWidth: .infinity).frame(height: hauteurMedia).clipped()
                Img.i("avatar_video")
                VStack {
                    Spacer()
                    HStack {
                        Text("REGARDER UN FILM").font(.system(size: 14, weight: .medium)).foregroundColor(.white)
                            .padding(16)
                        Spacer()
                    }
                }
            }
            .frame(height: hauteurMedia)
            .contentShape(Rectangle())
            .onTapGesture {
                if let u = URL(string: "https://www.youtube.com/watch?v=\(entree.contenu)") { UIApplication.shared.open(u) }
            }
        case .image:
            if !imageKO {
                ZStack(alignment: .topTrailing) {
                    Couleur.trackerPrimary
                    AsyncImage(url: URL(string: entree.contenu)) { ph in
                        switch ph {
                        case .success(let im): im.resizable().scaledToFit()
                        case .failure: Color.clear.onAppear { imageKO = true }
                        default: Color.clear
                        }
                    }
                    .frame(height: hauteurMedia).padding(.vertical, 16)
                    Img.i("avatar_photo")
                }
            }
        }
    }

    private func texte(titre: String, couleurTitre: Color, avatar: String, sousTitre: String? = nil) -> some View {
        ZStack(alignment: .topTrailing) {
            VStack(alignment: .leading, spacing: 8) {
                Text(titre).font(.system(size: 14, weight: .bold)).foregroundColor(couleurTitre)
                    .padding(.trailing, 55)
                if let st = sousTitre {
                    Text(st).font(.system(size: 14, weight: .bold)).foregroundColor(Color(white: 1, opacity: 0.54))
                        .fixedSize(horizontal: false, vertical: true)
                        .padding(.trailing, 72)
                }
                Text(entree.contenu).font(.system(size: 18)).foregroundColor(.white)
                    .fixedSize(horizontal: false, vertical: true)
            }
            .padding(16)
            .frame(maxWidth: .infinity, alignment: .leading)
            Img.i(avatar)
        }
        .background(Couleur.trackerPrimary)
    }
}


extension Escale {
    /// Lien Google Maps vers le panorama Street View (ouvre l'appli Google Maps si elle est installée).
    static func lienStreetView(_ id: String, cap: Double) -> URL? {
        var c = URLComponents(string: "https://www.google.com/maps/@")
        c?.queryItems = [URLQueryItem(name: "api", value: "1"), URLQueryItem(name: "map_action", value: "pano"),
                         URLQueryItem(name: "pano", value: id),
                         URLQueryItem(name: "heading", value: String(Int(cap.truncatingRemainder(dividingBy: 360))))]
        return c?.url
    }
}

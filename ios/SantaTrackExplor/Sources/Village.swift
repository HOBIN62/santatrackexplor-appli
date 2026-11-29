import SwiftUI
import WebKit

/// Jeux de la rubrique « Jouer », dans l'ordre de l'appli Android.
/// `page` : la version web du jeu sur le site (les jeux Android natifs sans version web restent verrouillés).
struct Jeu: Identifiable {
    let id: String
    let titre: String
    let image: String
    let page: String?
}

/// Jeu mis en avant en haut de « Jouer » (Android met aussi un jeu en grand en premier).
let jeuALaUne = "snowball"

let jeux: [Jeu] = [
    Jeu(id: "presentquest", titre: "La quête des cadeaux", image: "android_game_cards_present_quest", page: nil),
    Jeu(id: "gumball", titre: "Le flipper bonbons", image: "android_game_cards_gumball_tilt", page: "gumball"),
    Jeu(id: "memory", titre: "Memory", image: "android_game_cards_memory_match", page: "matching"),
    Jeu(id: "rocket", titre: "Le traîneau-fusée", image: "android_game_cards_rocket_sleigh", page: nil),
    Jeu(id: "dancer", titre: "La disco de Noël", image: "android_game_cards_dasher_dancer", page: nil),
    Jeu(id: "swim", titre: "Le pingouin nageur", image: "android_game_cards_penguin_swim", page: nil),
    Jeu(id: "run", titre: "La course de boules de neige", image: "android_game_cards_snowball_run", page: nil),
    Jeu(id: "cityquiz", titre: "Le quiz des villes", image: "android_game_cards_city_quiz", page: nil),
    Jeu(id: "throw", titre: "Lancer de cadeaux", image: "android_game_cards_present_throw", page: nil),
    Jeu(id: "jetpack", titre: "Fusée du lutin", image: "android_game_cards_elf_jetpack", page: "jetpack"),
    Jeu(id: "airport", titre: "L'aéroport du pôle Nord", image: "android_game_cards_airport", page: "airport"),
    Jeu(id: "boatload", titre: "Le lance-cadeaux", image: "android_game_cards_gift_slingshot", page: "boatload"),
    Jeu(id: "clausdraws", titre: "Dessine avec le père Noël", image: "android_game_cards_claus_draws", page: "santascanvas"),
    Jeu(id: "codeboogie", titre: "La danse du code", image: "android_game_cards_code_boogie", page: "codeboogie"),
    Jeu(id: "codelab", titre: "L'atelier de programmation", image: "android_game_cards_code_lab", page: "codelab"),
    Jeu(id: "jamband", titre: "Le groupe des lutins", image: "android_game_cards_elf_jamband", page: "jamband"),
    Jeu(id: "penguindash", titre: "La promenade du pingouin", image: "android_game_cards_penguin_dash", page: "penguindash"),
    Jeu(id: "presentbounce", titre: "Le cadeau rebondissant", image: "android_game_cards_present_bounce", page: "presentbounce"),
    Jeu(id: "presentdrop", titre: "Le lâcher de cadeaux", image: "android_game_cards_present_drop", page: "presentdrop"),
    Jeu(id: "racer", titre: "La course de Rudolphe", image: "android_game_cards_rudolph_racer", page: "racer"),
    Jeu(id: "runner", titre: "La course du renne", image: "android_game_cards_reigndeer_runner", page: "runner"),
    Jeu(id: "santasearch", titre: "Où est le père Noël", image: "android_game_cards_santa_search", page: "santasearch"),
    Jeu(id: "santaselfie", titre: "Le selfie du père Noël", image: "android_game_cards_santa_selfie", page: "santaselfie"),
    Jeu(id: "seasonofgiving", titre: "La saison des fêtes", image: "android_game_cards_season_of_giving", page: "seasonofgiving"),
    Jeu(id: "elfski", titre: "La descente en skis de l'elfe", image: "android_game_cards_elf_snowboarding", page: "elfski"),
    Jeu(id: "snowball", titre: "Tempête de boules de neige", image: "android_game_cards_snowball_storm", page: "snowball"),
    Jeu(id: "speedsketch", titre: "Esquisse rapide", image: "android_game_cards_speed_sketch", page: "speedsketch"),
    Jeu(id: "wrapbattle", titre: "Concours d'emballage de cadeaux", image: "android_game_cards_wrap_battle", page: "wrapbattle"),
    Jeu(id: "elfmaker", titre: "Créateur de lutin", image: "android_game_cards_elf_maker", page: "elfmaker"),
]

let siteJeux = "https://test.generationcineado.fr/"

private struct DecalageCle: PreferenceKey {
    static var defaultValue: CGFloat = 0
    static func reduce(value: inout CGFloat, nextValue: () -> CGFloat) { value = nextValue() }
}

/// Écran d'accueil (StartupActivity de l'appli Android) : en-tête qui se replie, Jouer, Regarder, Suivre.
struct VillageView: View {
    @EnvironmentObject var app: AppEtat
    @State private var maintenant = Horloge.maintenant()
    @State private var salut = false
    @State private var defilement: CGFloat = 0
    @State private var jeuOuvert: Jeu?
    @State private var partage = false
    private let minuteur = Timer.publish(every: 1, on: .main, in: .common).autoconnect()

    private var decollage: Int64 { Horloge.decollage() }
    private var phase: PhaseTournee {
        if maintenant < decollage { return .avant }
        if maintenant < Horloge.atterrissage() { return .enVol }
        return .apres
    }

    /// Hauteur de l'en-tête selon la hauteur d'écran (values-h420dp / h500dp / h720dp d'Android).
    private func hauteurEntete(_ h: CGFloat) -> CGFloat {
        h >= 720 ? 430 : h >= 500 ? 400 : h >= 420 ? 350 : 275
    }

    var body: some View {
        GeometryReader { geo in
            let hautSur = geo.safeAreaInsets.top
            let hEntete = hauteurEntete(geo.size.height + hautSur + geo.safeAreaInsets.bottom)
            let barre: CGFloat = 56 + hautSur
            let repli = min(1, max(0, defilement / max(1, hEntete + hautSur - barre)))
            ZStack(alignment: .top) {
                ScrollViewReader { lecteur in
                ScrollView(.vertical, showsIndicators: false) {
                    VStack(spacing: 0) {
                        GeometryReader { g in
                            entete(largeur: geo.size.width, hauteur: hEntete + hautSur, hautSur: hautSur,
                                   decalage: max(0, -g.frame(in: .named("village")).minY))
                                .preference(key: DecalageCle.self, value: -g.frame(in: .named("village")).minY)
                        }
                        .frame(height: hEntete + hautSur)
                        rayonJeux(largeur: geo.size.width).id("jeux")
                        rayonVideos(largeur: geo.size.width)
                        carteSuivi(largeur: geo.size.width).id("suivi")
                    }
                }
                .coordinateSpace(name: "village")
                .onPreferenceChange(DecalageCle.self) { defilement = $0 }
                .onAppear {
                    if app.basAuDepart {
                        DispatchQueue.main.asyncAfter(deadline: .now() + 1) { withAnimation { lecteur.scrollTo("suivi", anchor: .bottom) } }
                    }
                    if app.defilerAuDepart {
                        DispatchQueue.main.asyncAfter(deadline: .now() + 1) { withAnimation { lecteur.scrollTo("jeux", anchor: .top) } }
                    }
                }
                }

                // barre d'outils (SantaCollapsingToolbarLayout) : apparaît quand l'en-tête est replié
                ZStack(alignment: .bottom) {
                    (phase == .avant ? Color(hex: 0x64DDF6) : Color(hex: 0x08397E))
                        .opacity(repli >= 1 ? 1 : 0)
                        .animation(.easeInOut(duration: 0.2), value: repli >= 1)
                    HStack(spacing: 0) {
                        Img.i("santatracker_logo_startup").resizable().scaledToFit()
                            .frame(width: 170, height: 40).padding(.leading, 16)
                            .opacity(repli >= 1 ? 1 : 0)
                            .animation(.easeInOut(duration: 0.2), value: repli >= 1)
                        Spacer()
                        BoutonSon()
                        Menu {
                            Button { partage = true } label: { Label("Partager", systemImage: "square.and.arrow.up") }
                            Link(destination: URL(string: siteJeux)!) { Label("Le site SantaTrackExplor", systemImage: "safari") }
                            Button { app.toast("Cartes © OpenStreetMap, OpenFreeMap · Photos Wikimedia Commons") } label: {
                                Label("Mentions légales", systemImage: "info.circle")
                            }
                        } label: {
                            Image(systemName: "ellipsis").rotationEffect(.degrees(90))
                                .font(.system(size: 20, weight: .bold)).foregroundColor(.white)
                                .shadow(color: .black.opacity(0.3), radius: 2)
                                .frame(width: 44, height: 44)
                        }
                        .padding(.trailing, 4)
                    }
                    .frame(height: 56)
                }
                .frame(height: barre)
                .ignoresSafeArea(edges: .top)
            }
            .background(Couleur.villageFond)
            .ignoresSafeArea(edges: .top)
        }
        .background(Couleur.villageFond.ignoresSafeArea())
        .onReceive(minuteur) { _ in maintenant = Horloge.maintenant() }
        .onAppear {
            maintenant = Horloge.maintenant()
            if !app.suivi { Sons.partage.entrerVillage() }
        }
        .fullScreenCover(item: $jeuOuvert) { j in
            VueJeu(jeu: j).onAppear { Sons.partage.quitterVillage() }.onDisappear { Sons.partage.entrerVillage() }
        }
        .sheet(isPresented: $partage) {
            Partage(elements: ["Suis le père Noël avec SantaTrackExplor ! \(siteJeux)"])
        }
    }

    // MARK: - En-tête (village, logo, compte à rebours)

    private func entete(largeur: CGFloat, hauteur: CGFloat, hautSur: CGFloat, decalage: CGFloat) -> some View {
        let margeHaut: CGFloat = hauteur >= 720 + hautSur ? 32 : (hauteur - hautSur >= 420 ? 24 : 12)
        return ZStack(alignment: .top) {
            Img.i(phase == .avant ? "village_bg_countdown" : "village_bg_launch")
                .resizable().scaledToFill()
                .frame(width: largeur, height: hauteur).clipped()

            if phase == .avant {
                Img.i("ornament").resizable().scaledToFit()
                    .frame(width: largeur).padding(.top, hautSur)
            }

            Nuages(avion: phase == .avant)
                .frame(width: largeur, height: hauteur)

            if phase == .avant {
                PereNoelSalue(salut: $salut)
                    .frame(width: largeur, height: hauteur, alignment: .bottomTrailing)
            }

            VStack(spacing: 0) {
                // logo SantaTrackExplor (boussole + nom), à la place de « Google Santa Tracker »
                Img.i("google_logo").resizable().scaledToFit().frame(width: 32)
                    .padding(.bottom, 2)
                Img.i("santatracker_logo_startup").resizable().scaledToFit().frame(width: 240)
                if phase == .avant {
                    CompteARebours(reste: decollage - maintenant)
                        .padding(.top, 5)
                } else if phase == .enVol {
                    BoutonRouge(titre: "Suivre le père Noël") { app.ouvrirSuivi() }
                        .padding(.top, 4)
                }
            }
            .padding(.top, (hauteur - hautSur >= 430 ? 32 : margeHaut) + hautSur)
            .contentShape(Rectangle())
            .onLongPressGesture(minimumDuration: 1.2) { app.admin = true }

            Neige().frame(width: largeur, height: hauteur).allowsHitTesting(false)
        }
        .frame(width: largeur, height: hauteur)
        .offset(y: decalage * 0.5)           // effet de parallaxe, comme le CollapsingToolbarLayout
        .clipped()
    }

    // MARK: - Cartes (layout_village_card)

    private func colonnes(_ largeur: CGFloat) -> Int { max(1, Int(largeur / 180)) }

    private func entetePlus(_ verbe: String, largeur: CGFloat) -> some View {
        ZStack {
            // taille d'origine de l'ornement (242 × 142), comme sur Android
            Img.i("ornament").resizable().frame(width: 242, height: 142)
                .frame(width: largeur)
            GrandVerbe(texte: verbe)
        }
        .padding(.bottom, 16)
    }

    private func carte(image: String, titre: String, verrou: Bool, marge: CGFloat = 16, action: @escaping () -> Void) -> some View {
        VStack(spacing: 8) {
            ZStack {
                Img.i(image).resizable()
                if verrou { CoucheVerrou() }
            }
            .aspectRatio(126 / 112, contentMode: .fit)
            .padding(.leading, 8)
            Text(titre).font(.system(size: 20)).foregroundColor(.white)
                .multilineTextAlignment(.center).lineLimit(2).minimumScaleFactor(0.8)
                .padding(.horizontal, 4).padding(.bottom, 16)
        }
        .padding(.horizontal, marge)
        .contentShape(Rectangle())
        .onTapGesture(perform: action)
    }

    private func rayonJeux(largeur: CGFloat) -> some View {
        let n = colonnes(largeur)
        let lc = (largeur - 8) / CGFloat(n)
        return VStack(spacing: 0) {
            entetePlus("Jouer", largeur: largeur).padding(.top, 8)
            // jeu « à la une » en grand, seul sur sa ligne (carte « featured » de l'appli Android)
            if let v = jeux.first(where: { $0.id == jeuALaUne }) {
                carte(image: v.image, titre: v.titre, verrou: false, marge: 24) { jeuOuvert = v }
                    .frame(width: min(344, largeur))
                    .padding(.trailing, 8)
            }
            LazyVGrid(columns: Array(repeating: GridItem(.fixed(lc), spacing: 0), count: n), alignment: .center, spacing: 0) {
                // jeux jouables d'abord, ceux qui n'existent qu'en version Android à la fin
                ForEach(jeux.filter { $0.page != nil && $0.id != jeuALaUne } + jeux.filter { $0.page == nil }) { j in
                    carte(image: j.image, titre: j.titre, verrou: j.page == nil) {
                        if j.page != nil { jeuOuvert = j } else { app.toast("« \(j.titre) » arrive bientôt sur iPhone.") }
                    }
                }
            }
            .padding(.trailing, 8)
        }
    }

    // MARK: - « Regarder »

    private struct Video { let titre: String; let image: String; let id: String; let jour: Int }
    private let videos = [
        Video(titre: "La reprise du travail", image: "android_video_cards_santas_back", id: "zE_D9Vd69aw", jour: 1),
        Video(titre: "La farce au bureau", image: "android_video_cards_office_prank", id: "IXmDOu-eSx4", jour: 15),
        Video(titre: "Le covoiturage", image: "android_video_cards_carpool", id: "h83b1lWPuvQ", jour: 23),
    ]

    private func debloque(_ jour: Int) -> Bool {
        // débloquée le <jour> décembre de l'année de la tournée (0 h, heure de Paris)
        maintenant >= decollage - Int64(24 - jour) * 86_400_000 - 11 * 3_600_000
    }

    private func rayonVideos(largeur: CGFloat) -> some View {
        let n = colonnes(largeur)
        let lc = (largeur - 8) / CGFloat(n)
        return VStack(spacing: 0) {
            entetePlus("Regarder", largeur: largeur).padding(.top, 16)
            LazyVGrid(columns: Array(repeating: GridItem(.fixed(lc), spacing: 0), count: n), spacing: 0) {
                ForEach(videos, id: \.id) { v in
                    let ok = debloque(v.jour)
                    carte(image: v.image, titre: v.titre, verrou: !ok) {
                        if ok, let u = URL(string: "https://www.youtube.com/watch?v=\(v.id)") {
                            UIApplication.shared.open(u)
                        } else {
                            app.toast("Cette vidéo sera disponible le \(v.jour) décembre.")
                        }
                    }
                }
            }
            .padding(.trailing, 8)
            .padding(.bottom, 16)
        }
    }

    // MARK: - Carte « Suivre le père Noël » (en bas, comme sur Android)

    private func carteSuivi(largeur: CGFloat) -> some View {
        let l = min(largeur, 480)
        return ZStack(alignment: .top) {
            Img.i("tracker_card_bg").resizable().scaledToFill()
                .frame(width: largeur).clipped()
            VStack(spacing: 0) {
                GrandVerbe(texte: "Suivre le père Noël")
                    .padding(.top, 8)
                ZStack {
                    Img.i("android_game_cards_track_santa").resizable()
                    if phase != .enVol { CoucheVerrou() }
                }
                .aspectRatio(126 / 112, contentMode: .fit)
                .padding(.leading, 32).padding(.trailing, 20)
                .frame(width: l)
                .contentShape(Rectangle())
                .onTapGesture {
                    switch phase {
                    case .enVol: app.ouvrirSuivi()
                    case .avant: app.toast("Suivez le père Noël le 24 décembre.")
                    case .apres: app.toast("Le père Noël se prépare déjà pour l'année prochaine.")
                    }
                }
                .padding(.bottom, 40)
            }
            Neige(nombre: 40).allowsHitTesting(false)
        }
        .frame(width: largeur)
        .clipped()
    }
}

/// Feuille de partage iOS.
struct Partage: UIViewControllerRepresentable {
    let elements: [Any]
    func makeUIViewController(context: Context) -> UIActivityViewController {
        UIActivityViewController(activityItems: elements, applicationActivities: nil)
    }
    func updateUIViewController(_ c: UIActivityViewController, context: Context) {}
}

/// Un jeu ouvert en plein écran (comme les « scènes web » de l'appli Android).
struct VueJeu: View {
    let jeu: Jeu
    @Environment(\.dismiss) private var fermer
    @State private var charge = false
    var body: some View {
        ZStack(alignment: .topLeading) {
            Color(hex: 0x4898A0).ignoresSafeArea()
            if !charge {
                VStack(spacing: 16) {
                    Img.i(jeu.image).resizable().aspectRatio(126 / 112, contentMode: .fit).padding(.horizontal, 32)
                    ProgressView().tint(.white)
                    Text(jeu.titre).font(.system(size: 20)).foregroundColor(.white)
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity)
            }
            PageWeb(url: URL(string: siteJeux + (jeu.page ?? "") + ".html")!, charge: $charge)
                .opacity(charge ? 1 : 0)
                .ignoresSafeArea()
            Button { fermer() } label: {
                Image(systemName: "xmark").font(.system(size: 18, weight: .bold)).foregroundColor(.white)
                    .frame(width: 40, height: 40).background(Circle().fill(Color.black.opacity(0.45)))
            }
            .padding(.leading, 12).padding(.top, 8)
        }
    }
}

struct PageWeb: UIViewRepresentable {
    let url: URL
    @Binding var charge: Bool
    func makeCoordinator() -> C { C(self) }
    func makeUIView(context: Context) -> WKWebView {
        let conf = WKWebViewConfiguration()
        conf.allowsInlineMediaPlayback = true
        conf.mediaTypesRequiringUserActionForPlayback = []
        let w = WKWebView(frame: .zero, configuration: conf)
        w.navigationDelegate = context.coordinator
        w.scrollView.bounces = false
        w.load(URLRequest(url: url))
        return w
    }
    func updateUIView(_ w: WKWebView, context: Context) {}
    final class C: NSObject, WKNavigationDelegate {
        let p: PageWeb
        init(_ p: PageWeb) { self.p = p }
        func webView(_ w: WKWebView, didFinish n: WKNavigation!) {
            DispatchQueue.main.asyncAfter(deadline: .now() + 1.5) { self.p.charge = true }
        }
        func webView(_ w: WKWebView, didFail n: WKNavigation!, withError e: Error) { p.charge = true }
        func webView(_ w: WKWebView, didFailProvisionalNavigation n: WKNavigation!, withError e: Error) { p.charge = true }
    }
}

enum PhaseTournee { case avant, enVol, apres }

/// Voile + cadenas des cartes verrouillées (layout_card_locked_layer).
struct CoucheVerrou: View {
    var body: some View {
        GeometryReader { g in
            ZStack {
                Img.i("locked_layer").resizable()
                HStack(spacing: 0) {
                    Spacer().frame(width: g.size.width * 56 / 121 - 37.5)
                    Img.i("locked").resizable().frame(width: 75, height: 75)
                    Spacer()
                }
            }
        }
    }
}

/// Bouton rouge « Suivre le père Noël » (track_santa_btn.9.png).
struct BoutonRouge: View {
    let titre: String
    let action: () -> Void
    var body: some View {
        Button(action: action) {
            Text(titre.uppercased())
                .font(.system(size: 15, weight: .bold))
                .foregroundColor(.white)
                .padding(.horizontal, 20).padding(.vertical, 20)
                .background(
                    Image(uiImage: Img.ui("track_santa_btn")
                        .resizableImage(withCapInsets: UIEdgeInsets(top: 13.3, left: 13.7, bottom: 14.7, right: 15.3)))
                        .resizable()
                )
        }
        .buttonStyle(.plain)
    }
}

/// Les quatre blocs de glace du compte à rebours.
struct CompteARebours: View {
    let reste: Int64
    var body: some View {
        let s = max(0, reste / 1000)
        let valeurs = [s / 86400, (s % 86400) / 3600, (s % 3600) / 60, s % 60]
        let titres = ["Jours", "Heures", "Min.", "s"]
        VStack(spacing: 5) {
            HStack(spacing: 4) {
                ForEach(0..<4, id: \.self) { i in
                    VStack(spacing: 0) {
                        ZStack {
                            Img.i("countdown_box_end").resizable().frame(width: 50, height: 50)
                            Text(String(format: "%02d", valeurs[i]))
                                .font(.system(size: 25, weight: .bold)).foregroundColor(.white)
                                .monospacedDigit()
                        }
                        Text(titres[i].uppercased())
                            .font(.system(size: 10, weight: .bold)).foregroundColor(.white)
                            .padding(.top, -11)
                    }
                }
            }
            Text("AVANT LE DÉCOLLAGE")
                .font(.system(size: 20, weight: .bold)).foregroundColor(.white)
                .shadow(color: Couleur.bleuFonce, radius: 0.4, x: 0, y: 1)
        }
    }
}

/// Le père Noël qui salue en bas à droite (santa_body + santa_arm).
struct PereNoelSalue: View {
    @Binding var salut: Bool
    @State private var angle: Double = 0
    var body: some View {
        ZStack(alignment: .bottomTrailing) {
            Img.i("santa_arm")
                .rotationEffect(.degrees(angle), anchor: .bottomTrailing)
                .padding(.trailing, 100).padding(.bottom, 30)
            Img.i("santa_body")
                .padding(.bottom, -60)
        }
        .onTapGesture { saluer() }
        .onAppear { DispatchQueue.main.asyncAfter(deadline: .now() + 0.8) { saluer(son: false) } }
    }

    private func saluer(son: Bool = true) {
        if son { Sons.partage.hoHoHo() }
        withAnimation(.easeInOut(duration: 0.2).repeatCount(6, autoreverses: true)) { angle = -15 }
        DispatchQueue.main.asyncAfter(deadline: .now() + 1.25) { angle = 0 }
    }
}

/// Nuages (et avion pendant le compte à rebours) qui traversent le ciel.
struct Nuages: View {
    var avion: Bool
    var body: some View {
        TimelineView(.animation) { tl in
            let t = tl.date.timeIntervalSinceReferenceDate
            GeometryReader { g in
                let w = g.size.width, h = g.size.height
                ZStack(alignment: .topLeading) {
                    ForEach(0..<4, id: \.self) { i in
                        let vitesse = [70.0, 95.0, 120.0, 85.0][i]
                        let y = h * [0.18, 0.33, 0.12, 0.45][i]
                        let taille = [1.0, 0.8, 0.65, 0.9][i]
                        let x = (t / vitesse + Double(i) * 0.27).truncatingRemainder(dividingBy: 1) * (w + 120) - 60
                        Img.i("cloud").resizable().frame(width: 46 * taille, height: 28 * taille)
                            .position(x: x, y: y)
                    }
                    if avion {
                        let x = (t / 40).truncatingRemainder(dividingBy: 1) * (w * 3) - 80
                        Img.i("plane").resizable().frame(width: 57, height: 28)
                            .position(x: x, y: h * 0.25)
                    }
                }
            }
        }
        .allowsHitTesting(false)
    }
}

/// Flocons de neige (SnowFlakeView).
struct Neige: View {
    var nombre = 60
    private let flocons: [(Double, Double, Double, Double)] = (0..<120).map { _ in
        (Double.random(in: 0...1), Double.random(in: 0...1), Double.random(in: 1.5...4), Double.random(in: 25...60))
    }
    var body: some View {
        TimelineView(.animation) { tl in
            Canvas { ctx, size in
                let t = tl.date.timeIntervalSinceReferenceDate
                for k in 0..<min(nombre, flocons.count) {
                    let (x0, y0, r, v) = flocons[k]
                    let y = (y0 * size.height + t * v).truncatingRemainder(dividingBy: size.height + 10) - 5
                    let x = x0 * size.width + sin(t * 0.8 + Double(k)) * 8
                    ctx.fill(Path(ellipseIn: CGRect(x: x, y: y, width: r, height: r)), with: .color(.white.opacity(0.85)))
                }
            }
        }
    }
}

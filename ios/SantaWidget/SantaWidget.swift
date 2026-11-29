import WidgetKit
import SwiftUI
import ActivityKit

@main
struct SantaWidgets: WidgetBundle {
    var body: some Widget {
        WidgetPereNoel()
        if #available(iOS 16.2, *) {
            ActiviteEnDirect()
        }
    }
}

// MARK: - Données d'un instant (calculées à partir de l'itinéraire inclus)

struct Instant: TimelineEntry {
    let date: Date
    let phase: EtatPereNoel.Phase
    let ville: String
    let region: String
    let echeance: Date        // décollage, arrivée ou départ
    let cadeaux: Int64
    let decollage: Date
}

private func ms(_ d: Date) -> Int64 { Int64(d.timeIntervalSince1970 * 1000) }
private func date(_ ms: Int64) -> Date { Date(timeIntervalSince1970: Double(ms) / 1000) }

func instant(_ d: Date) -> Instant {
    let it = Itineraire.partage
    it.charger()
    let t = ms(d)
    let dec = date(Horloge.decollage())
    guard let e = it.etat(t) else {
        return Instant(date: d, phase: .avant, ville: "Pôle Nord", region: "", echeance: dec, cadeaux: 0, decollage: dec)
    }
    switch e.phase {
    case .avant:
        return Instant(date: d, phase: .avant, ville: "Pôle Nord", region: "Arctique", echeance: dec, cadeaux: 0, decollage: dec)
    case .fini:
        return Instant(date: d, phase: .fini, ville: "Pôle Nord", region: "Arctique", echeance: d, cadeaux: e.cadeaux, decollage: dec)
    default:
        return Instant(date: d, phase: e.phase, ville: e.cible.ville, region: e.cible.region,
                       echeance: date(t + e.rebours), cadeaux: e.cadeaux, decollage: dec)
    }
}

struct Fournisseur: TimelineProvider {
    func placeholder(in context: Context) -> Instant { instant(Date()) }
    func getSnapshot(in context: Context, completion: @escaping (Instant) -> Void) { completion(instant(Date())) }

    func getTimeline(in context: Context, completion: @escaping (Timeline<Instant>) -> Void) {
        let maintenant = Date()
        let dec = date(Horloge.decollage()), fin = date(Horloge.atterrissage())
        var dates: [Date] = []
        if maintenant < dec {
            // une entrée par heure jusqu'au départ (le compte à rebours s'affiche en direct)
            var d = maintenant
            while d < dec && dates.count < 48 { dates.append(d); d = d.addingTimeInterval(3600) }
            if dec.timeIntervalSince(maintenant) < 48 * 3600 { dates.append(dec) }
        } else if maintenant < fin {
            // pendant la tournée : une entrée par minute pendant 1 h (ville et cadeaux à jour)
            for k in 0..<60 { dates.append(maintenant.addingTimeInterval(Double(k) * 60)) }
        } else {
            dates = [maintenant]
        }
        let entrees = dates.map(instant)
        let suite: Date = maintenant < fin ? (dates.last ?? maintenant).addingTimeInterval(60) : fin.addingTimeInterval(7 * 3600)
        completion(Timeline(entries: entrees, policy: .after(suite)))
    }
}

// MARK: - Widget écran d'accueil et écran verrouillé

struct WidgetPereNoel: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "SantaTrackExplor", provider: Fournisseur()) { e in
            VueWidget(e: e)
        }
        .configurationDisplayName("SantaTrackExplor")
        .description("Le compte à rebours avant le départ, puis le père Noël en direct le 24 décembre.")
        .supportedFamilies([.systemSmall, .systemMedium, .accessoryRectangular, .accessoryCircular, .accessoryInline])
    }
}

struct VueWidget: View {
    let e: Instant
    @Environment(\.widgetFamily) var famille

    var body: some View {
        Group {
            if #available(iOS 17.0, *) {
                AvecFond { fond in corps(fond: fond) }
            } else {
                corps(fond: true)
            }
        }
        .widgetURL(URL(string: "santatrackexplor://suivi"))
        .modifier(FondWidget(phase: e.phase, famille: famille))
    }

    @ViewBuilder
    private func corps(fond: Bool) -> some View {
        switch famille {
        case .accessoryInline: inline
        case .accessoryCircular: circulaire
        case .accessoryRectangular: rectangulaire
        case .systemMedium: moyen
        default:
            // Sans fond = mode « En veille » (StandBy) : iPhone en charge, posé sur le côté
            if fond { petit } else { VueChevet(e: e) }
        }
    }

    private var jours: Int { max(0, Int(e.decollage.timeIntervalSince(e.date) / 86400)) }

    // Petit widget
    private var petit: some View {
        VStack(alignment: .leading, spacing: 2) {
            switch e.phase {
            case .avant:
                Img.i("santatracker_logo_startup").resizable().scaledToFit().frame(height: 20)
                Spacer(minLength: 0)
                if jours >= 1 {
                    Text("\(jours)").font(.system(size: 44, weight: .bold)).foregroundColor(.white)
                    Text(jours > 1 ? "JOURS AVANT LE DÉCOLLAGE" : "JOUR AVANT LE DÉCOLLAGE")
                        .font(.system(size: 11, weight: .bold)).foregroundColor(.white)
                } else {
                    Text(e.decollage, style: .timer).font(.system(size: 30, weight: .bold)).foregroundColor(.white)
                        .monospacedDigit()
                    Text("AVANT LE DÉCOLLAGE").font(.system(size: 11, weight: .bold)).foregroundColor(.white)
                }
            case .vol, .escale:
                HStack {
                    Text(e.phase == .vol ? "DESTINATION SUIVANTE" : "POSITION ACTUELLE")
                        .font(.system(size: 10, weight: .medium)).foregroundColor(.white)
                    Spacer(minLength: 0)
                }
                Text(e.ville).font(.system(size: 20, weight: .bold)).foregroundColor(.white)
                    .lineLimit(2).minimumScaleFactor(0.6)
                Spacer(minLength: 0)
                Text(e.phase == .vol ? "ARRIVÉE DANS" : "DÉPART DANS").font(.system(size: 10)).foregroundColor(.white)
                Text(e.echeance, style: .timer).font(.system(size: 18)).foregroundColor(Couleur.dashboardTexte)
                    .monospacedDigit()
                Text(Format.nombre(e.cadeaux) + " cadeaux").font(.system(size: 10)).foregroundColor(.white.opacity(0.9))
                    .lineLimit(1).minimumScaleFactor(0.7)
            default:
                Img.i("santatracker_logo_startup").resizable().scaledToFit().frame(height: 20)
                Spacer(minLength: 0)
                Text("Le père Noël est rentré au pôle Nord !").font(.system(size: 15, weight: .bold))
                    .foregroundColor(.white)
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
    }

    // Widget moyen
    private var moyen: some View {
        HStack(spacing: 10) {
            petit
            Group {
                if e.phase == .escale { Img.i("marker_santa_presents1") }
                else if e.phase == .vol { Img.i("santa_e") }
                else { Img.i("avatar_santa").resizable().scaledToFit().frame(width: 90) }
            }
            .frame(width: 100)
        }
    }

    // Écran verrouillé
    private var rectangulaire: some View {
        VStack(alignment: .leading, spacing: 1) {
            switch e.phase {
            case .avant:
                Text("🎅 Décollage dans").font(.system(size: 13, weight: .semibold))
                if jours >= 1 { Text("\(jours) jour\(jours > 1 ? "s" : "")").font(.system(size: 20, weight: .bold)) }
                else { Text(e.decollage, style: .timer).font(.system(size: 20, weight: .bold)).monospacedDigit() }
            case .vol, .escale:
                Text(e.phase == .vol ? "🛷 Vers " + e.ville : "🎁 " + e.ville).font(.system(size: 13, weight: .semibold))
                    .lineLimit(1)
                HStack(spacing: 4) {
                    Text(e.phase == .vol ? "Arrivée" : "Départ").font(.system(size: 13))
                    Text(e.echeance, style: .timer).font(.system(size: 13, weight: .bold)).monospacedDigit()
                }
                Text(Format.nombre(e.cadeaux) + " cadeaux").font(.system(size: 11)).lineLimit(1)
            default:
                Text("🎅 Le père Noël").font(.system(size: 13, weight: .semibold))
                Text("est rentré au pôle Nord").font(.system(size: 13))
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private var circulaire: some View {
        VStack(spacing: 0) {
            Text("🎅").font(.system(size: 16))
            if e.phase == .avant { Text(jours >= 1 ? "J-\(jours)" : "J-0").font(.system(size: 14, weight: .bold)) }
            else { Text(e.phase == .fini ? "Fini" : "En vol").font(.system(size: 11, weight: .bold)) }
        }
    }

    private var inline: some View {
        Group {
            switch e.phase {
            case .avant: Text("🎅 Départ dans \(jours) j")
            case .vol: Text("🛷 Vers \(e.ville)")
            case .escale: Text("🎁 \(e.ville)")
            default: Text("🎅 Rentré au pôle Nord")
            }
        }
    }
}

/// Fond du widget : village (avant), vert du suivi (pendant), nuit (après).
struct FondWidget: ViewModifier {
    let phase: EtatPereNoel.Phase
    let famille: WidgetFamily
    func body(content: Content) -> some View {
        let fond: AnyView = {
            switch famille {
            case .accessoryInline, .accessoryCircular, .accessoryRectangular:
                return AnyView(Color.clear)
            default:
                switch phase {
                case .avant: return AnyView(Img.i("widget_fond_compte").resizable().scaledToFill())
                case .vol, .escale: return AnyView(Couleur.trackerPrimary)
                default: return AnyView(Img.i("widget_fond_nuit").resizable().scaledToFill())
                }
            }
        }()
        if #available(iOS 17.0, *) {
            content.containerBackground(for: .widget) { fond }
        } else {
            content.padding().background(fond)
        }
    }
}

// MARK: - Activité en direct (écran verrouillé et Dynamic Island)

@available(iOS 16.2, *)
struct ActiviteEnDirect: Widget {
    var body: some WidgetConfiguration {
        ActivityConfiguration(for: ActiviteSuiviAttributs.self) { ctx in
            VueActivite(s: ctx.state)
                .activityBackgroundTint(Couleur.trackerPrimary)
                .activitySystemActionForegroundColor(.white)
                .widgetURL(URL(string: "santatrackexplor://suivi"))
        } dynamicIsland: { ctx in
            DynamicIsland {
                DynamicIslandExpandedRegion(.leading) {
                    Img.i("avatar_santa").resizable().scaledToFit().frame(width: 44)
                }
                DynamicIslandExpandedRegion(.trailing) {
                    Text(ctx.state.echeance, style: .timer).font(.system(size: 18, weight: .bold)).monospacedDigit()
                        .foregroundColor(Couleur.dashboardTexte).frame(width: 70)
                }
                DynamicIslandExpandedRegion(.center) {
                    Text(titre(ctx.state)).font(.system(size: 12)).foregroundColor(.white.opacity(0.8))
                    Text(ctx.state.ville).font(.system(size: 18, weight: .bold)).lineLimit(1)
                }
                DynamicIslandExpandedRegion(.bottom) {
                    ProgressView(timerInterval: ctx.state.debutTournee...ctx.state.finTournee, countsDown: false) { EmptyView() }
                        currentValueLabel: { EmptyView() }
                        .tint(Couleur.trackerAccent)
                }
            } compactLeading: {
                Text("🎅")
            } compactTrailing: {
                Text(ctx.state.echeance, style: .timer).monospacedDigit().frame(width: 52)
                    .foregroundColor(Couleur.dashboardTexte)
            } minimal: {
                Text("🎅")
            }
            .widgetURL(URL(string: "santatrackexplor://suivi"))
        }
    }

    private func titre(_ s: ActiviteSuiviAttributs.ContentState) -> String {
        switch s.phase {
        case "avant": return "Décollage dans"
        case "vol": return "Destination suivante"
        case "escale": return "Position actuelle"
        default: return "De retour au"
        }
    }
}

@available(iOS 16.2, *)
struct VueActivite: View {
    let s: ActiviteSuiviAttributs.ContentState
    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack(alignment: .center, spacing: 12) {
                Img.i(s.phase == "escale" ? "marker_santa_presents1" : (s.phase == "vol" ? "santa_e" : "avatar_santa"))
                    .resizable().scaledToFit().frame(width: 54, height: 54)
                VStack(alignment: .leading, spacing: 2) {
                    Text(etiquette).font(.system(size: 12)).foregroundColor(.white)
                    Text(s.ville).font(.system(size: 20, weight: .bold)).foregroundColor(.white).lineLimit(1)
                    if !s.region.isEmpty {
                        Text(s.region.uppercased()).font(.system(size: 11)).foregroundColor(.white.opacity(0.85)).lineLimit(1)
                    }
                }
                Spacer(minLength: 0)
                VStack(alignment: .trailing, spacing: 2) {
                    Text(s.phase == "vol" ? "ARRIVÉE DANS" : (s.phase == "escale" ? "DÉPART DANS" : (s.phase == "avant" ? "DÉCOLLAGE" : "")))
                        .font(.system(size: 11)).foregroundColor(.white)
                    if s.phase != "fini" {
                        Text(s.echeance, style: .timer).font(.system(size: 22, weight: .bold)).monospacedDigit()
                            .foregroundColor(Couleur.dashboardTexte).multilineTextAlignment(.trailing)
                    }
                }
            }
            HStack {
                Text("CADEAUX DISTRIBUÉS").font(.system(size: 11)).foregroundColor(.white)
                Spacer()
                Text(Format.nombre(s.cadeaux)).font(.system(size: 13, weight: .semibold)).foregroundColor(Couleur.dashboardTexte)
            }
            ProgressView(timerInterval: s.debutTournee...s.finTournee, countsDown: false) { EmptyView() }
                currentValueLabel: { EmptyView() }
                .tint(Couleur.trackerAccent)
        }
        .padding(16)
    }

    private var etiquette: String {
        switch s.phase {
        case "avant": return "Le père Noël se prépare au"
        case "vol": return "Destination suivante"
        case "escale": return "Position actuelle"
        default: return "De retour au"
        }
    }
}


/// Lit si le widget est affiché avec son fond (non en mode « En veille »).
@available(iOS 17.0, *)
struct AvecFond<C: View>: View {
    @Environment(\.showsWidgetContainerBackground) private var fond
    let contenu: (Bool) -> C
    var body: some View { contenu(fond) }
}

/// Widget de chevet pour le mode « En veille » (StandBy) : en grand, lisible de loin,
/// sur fond noir. La nuit, l'iPhone le teinte en rouge tout seul.
struct VueChevet: View {
    let e: Instant
    private var jours: Int { max(0, Int(e.decollage.timeIntervalSince(e.date) / 86400)) }

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            HStack(alignment: .center, spacing: 8) {
                Img.i(image).resizable().scaledToFit().frame(width: 46, height: 40)
                Text(titre).font(.system(size: 13, weight: .heavy)).foregroundColor(.white.opacity(0.85))
                    .lineLimit(2).minimumScaleFactor(0.7)
                Spacer(minLength: 0)
            }
            Spacer(minLength: 0)
            switch e.phase {
            case .avant:
                if jours >= 1 {
                    Text("\(jours) jour\(jours > 1 ? "s" : "")").font(.system(size: 40, weight: .heavy)).foregroundColor(.white)
                        .lineLimit(1).minimumScaleFactor(0.5)
                } else {
                    Text(e.decollage, style: .timer).font(.system(size: 36, weight: .heavy)).monospacedDigit()
                        .foregroundColor(Couleur.dashboardTexte).lineLimit(1).minimumScaleFactor(0.5)
                }
            case .vol, .escale:
                Text(e.ville).font(.system(size: 30, weight: .heavy)).foregroundColor(.white)
                    .lineLimit(2).minimumScaleFactor(0.45)
                HStack(spacing: 6) {
                    Text(e.phase == .vol ? "dans" : "repart dans").font(.system(size: 15, weight: .semibold))
                        .foregroundColor(.white.opacity(0.8))
                    Text(e.echeance, style: .timer).font(.system(size: 24, weight: .bold)).monospacedDigit()
                        .foregroundColor(Couleur.dashboardTexte).lineLimit(1).minimumScaleFactor(0.6)
                }
            default:
                Text("Rentré au pôle Nord !").font(.system(size: 26, weight: .heavy)).foregroundColor(.white)
                    .lineLimit(2).minimumScaleFactor(0.5)
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
    }

    private var image: String {
        switch e.phase {
        case .vol: return "santa_e"
        case .escale: return "marker_santa_presents1"
        default: return "avatar_santa"
        }
    }
    private var titre: String {
        switch e.phase {
        case .avant: return "DÉCOLLAGE DANS"
        case .vol: return "EN ROUTE VERS"
        case .escale: return "LE PÈRE NOËL EST À"
        default: return "LE PÈRE NOËL EST"
        }
    }
}

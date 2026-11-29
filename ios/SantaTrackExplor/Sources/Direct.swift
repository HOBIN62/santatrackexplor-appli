import Foundation
import UserNotifications
import ActivityKit
import BackgroundTasks
import WidgetKit

/// Notifications, activité en direct (écran verrouillé) et mise à jour en arrière-plan.
enum Direct {
    static let tacheFond = "fr.generationcineado.santatrackexplor.maj"

    // MARK: Notifications (comme SantaNotificationBuilder sur Android)

    static func preparerNotifications() {
        let c = UNUserNotificationCenter.current()
        c.requestAuthorization(options: [.alert, .sound, .badge]) { ok, _ in
            guard ok else { return }
            programmer()
        }
    }

    /// Programme (ou reprogramme) les rappels de la tournée de cette année, à l'heure réelle.
    static func programmer() {
        let c = UNUserNotificationCenter.current()
        let it = Itineraire.partage
        it.charger()
        let dec = Horloge.decollage(), fin = Horloge.atterrissage()
        var rappels: [(String, Int64, String, String)] = [
            ("ste-1dec", dec - 23 * 86_400_000 - 11 * 3_600_000, "🎄 Le compte à rebours a commencé !",
             "Plus que 24 jours avant le départ du père Noël. Viens jouer au village des lutins."),
            ("ste-veille", dec - 24 * 3_600_000, "🎅 C'est demain !",
             "Le père Noël décolle demain à 11 h. Prépare-toi à le suivre en direct."),
            ("ste-h1", dec - 3_600_000, "🦌 Le père Noël décolle dans 1 heure !",
             "Les rennes sont prêts. Rendez-vous à 11 h pour le suivre en direct."),
            ("ste-depart", dec, "🛷 Le père Noël vient de s'envoler !",
             "Suis sa tournée en direct dans SantaTrackExplor."),
            ("ste-fin", fin, "🌟 Le père Noël est rentré au pôle Nord",
             "Merci d'avoir suivi sa tournée ! Joyeux Noël 🎁"),
        ]
        if let paris = it.escales.first(where: { $0.ville == "Paris" }) {
            rappels.append(("ste-france", paris.arrivee - 10 * 60_000, "🇫🇷 Le père Noël arrive en France !",
                            "Il sera au-dessus de Paris dans 10 minutes. Vite, au lit !"))
        }
        c.removePendingNotificationRequests(withIdentifiers: rappels.map { $0.0 })
        let maintenant = Horloge.reel()
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = .current
        for (id, quand, titre, texte) in rappels where quand > maintenant {
            let contenu = UNMutableNotificationContent()
            contenu.title = titre
            contenu.body = texte
            contenu.sound = .default
            let d = Date(timeIntervalSince1970: Double(quand) / 1000)
            let comp = cal.dateComponents([.year, .month, .day, .hour, .minute, .second], from: d)
            c.add(UNNotificationRequest(identifier: id, content: contenu,
                                        trigger: UNCalendarNotificationTrigger(dateMatching: comp, repeats: false)))
        }
    }

    // MARK: Activité en direct

    /// Date réelle correspondant à une heure de l'appli (utile quand l'admin accélère le temps).
    private static func reelle(_ t: Int64) -> Date {
        let v = Horloge.actif ? Horloge.vitesse : 1
        let r = Double(Horloge.reel()) + Double(t - Horloge.maintenant()) / v
        return Date(timeIntervalSince1970: r / 1000)
    }

    static func etatActuel() -> ActiviteSuiviAttributs.ContentState? {
        let it = Itineraire.partage
        it.charger()
        let t = Horloge.maintenant()
        guard let e = it.etat(t) else { return nil }
        let dec = Horloge.decollage(), fin = Horloge.atterrissage()
        let phase: String, ville: String, region: String, echeance: Int64
        switch e.phase {
        case .avant: phase = "avant"; ville = "Pôle Nord"; region = "Arctique"; echeance = dec
        case .vol: phase = "vol"; ville = e.cible.ville; region = e.cible.region; echeance = t + e.rebours
        case .escale: phase = "escale"; ville = e.cible.ville; region = e.cible.region; echeance = t + e.rebours
        case .fini: phase = "fini"; ville = "Pôle Nord"; region = "Arctique"; echeance = t
        }
        return .init(phase: phase, ville: ville, region: region, echeance: reelle(echeance), cadeaux: e.cadeaux,
                     debutTournee: reelle(dec), finTournee: reelle(fin))
    }

    /// Démarre ou met à jour l'activité en direct : de 6 h avant le départ jusqu'au retour au pôle Nord.
    static func mettreAJour() {
        guard #available(iOS 16.2, *) else { return }
        guard let s = etatActuel() else { return }
        let t = Horloge.maintenant()
        let fenetre = t >= Horloge.decollage() - 6 * 3_600_000 && t < Horloge.atterrissage() + 10 * 60_000
        let activites = Activity<ActiviteSuiviAttributs>.activities
        Task {
            if !fenetre || s.phase == "fini" {
                for a in activites {
                    await a.end(ActivityContent(state: s, staleDate: nil), dismissalPolicy: s.phase == "fini" ? .default : .immediate)
                }
                return
            }
            let contenu = ActivityContent(state: s, staleDate: s.echeance.addingTimeInterval(120))
            if let a = activites.first {
                await a.update(contenu)
            } else if ActivityAuthorizationInfo().areActivitiesEnabled {
                _ = try? Activity.request(attributes: ActiviteSuiviAttributs(), content: contenu, pushType: nil)
            }
        }
    }

    // MARK: Arrière-plan

    static func enregistrerTacheFond() {
        BGTaskScheduler.shared.register(forTaskWithIdentifier: tacheFond, using: nil) { tache in
            mettreAJour()
            WidgetCenter.shared.reloadAllTimelines()
            programmerTacheFond()
            DispatchQueue.main.asyncAfter(deadline: .now() + 3) { tache.setTaskCompleted(success: true) }
        }
    }

    static func programmerTacheFond() {
        let r = BGAppRefreshTaskRequest(identifier: tacheFond)
        r.earliestBeginDate = Date().addingTimeInterval(5 * 60)
        try? BGTaskScheduler.shared.submit(r)
    }
}

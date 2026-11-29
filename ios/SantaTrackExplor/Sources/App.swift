import SwiftUI
import WidgetKit

@main
struct SantaTrackExplorApp: App {
    @StateObject private var etat = AppEtat()
    @Environment(\.scenePhase) private var scene

    init() { Direct.enregistrerTacheFond() }

    var body: some Scene {
        WindowGroup {
            Racine()
                .environmentObject(etat)
                .preferredColorScheme(.dark)
                .onOpenURL { url in etat.lienOuvert(url) }
        }
        .onChange(of: scene) { p in
            switch p {
            case .active:
                Direct.mettreAJour()
                if DemandeSuivi.consommer() { etat.ouvrirSuivi() }
            case .background:
                Direct.mettreAJour()
                Direct.programmerTacheFond()
                WidgetCenter.shared.reloadAllTimelines()
            default: break
            }
        }
    }
}

final class AppEtat: ObservableObject {
    @Published var suivi = false
    @Published var admin = false
    @Published var messageToast: String?
    /// Change à chaque modification de l'heure par l'admin (force le rafraîchissement).
    @Published var version = 0
    /// Essais automatiques : ouvrir directement la liste des fiches.
    let fichesAuDepart = ProcessInfo.processInfo.arguments.contains("-fiches")
    /// Essais automatiques : faire défiler l'accueil jusqu'aux jeux.
    let defilerAuDepart = ProcessInfo.processInfo.arguments.contains("-defiler")
    let basAuDepart = ProcessInfo.processInfo.arguments.contains("-bas")

    init() {
        // Pour les essais automatiques : -heure <ms depuis 1970> [-vitesse x] [-suivi]
        let a = ProcessInfo.processInfo.arguments
        if let i = a.firstIndex(of: "-heure"), i + 1 < a.count, let ms = Int64(a[i + 1]) {
            var v = 1.0
            if let j = a.firstIndex(of: "-vitesse"), j + 1 < a.count { v = Double(a[j + 1]) ?? 1 }
            Horloge.regler(cible: ms, vitesse: v)
        }
        if a.contains("-suivi") { suivi = true }
        // « Dis Siri, suivre le père Noël… »
        if DemandeSuivi.consommer() { suivi = true }
        NotificationCenter.default.addObserver(forName: DemandeSuivi.notification, object: nil, queue: .main) { [weak self] _ in
            if DemandeSuivi.consommer() { self?.ouvrirSuivi() }
        }
    }

    func ouvrirSuivi() {
        Itineraire.partage.charger()
        suivi = true
    }

    func toast(_ m: String) {
        withAnimation { messageToast = m }
        let actuel = m
        DispatchQueue.main.asyncAfter(deadline: .now() + 2.5) {
            if self.messageToast == actuel { withAnimation { self.messageToast = nil } }
        }
    }

    func heureChangee() {
        Itineraire.partage.charger()
        version += 1
        Direct.mettreAJour()
    }

    private var minuteurDirect: Timer?
    func demarrerDirect() {
        // pas de demande d'autorisation pendant les essais automatiques
        if !ProcessInfo.processInfo.arguments.contains("-essai") { Direct.preparerNotifications() }
        Direct.mettreAJour()
        minuteurDirect?.invalidate()
        // l'activité en direct est rafraîchie tant que l'appli est ouverte
        minuteurDirect = Timer.scheduledTimer(withTimeInterval: 15, repeats: true) { _ in Direct.mettreAJour() }
    }

    func lienOuvert(_ url: URL) {
        if url.host == "suivi" { ouvrirSuivi() }
    }
}

struct Racine: View {
    @EnvironmentObject var app: AppEtat
    var body: some View {
        ZStack {
            VillageView().id(app.version)
            if app.suivi {
                SuiviView().id(app.version)
                    .transition(.move(edge: .trailing))
                    .zIndex(1)
            }
            if let m = app.messageToast {
                VStack {
                    Spacer()
                    Text(m)
                        .font(.system(size: 14))
                        .foregroundColor(.white)
                        .padding(.horizontal, 16).padding(.vertical, 10)
                        .background(Capsule().fill(Color(white: 0.2).opacity(0.92)))
                        .padding(.bottom, 60).padding(.horizontal, 24)
                        .multilineTextAlignment(.center)
                }
                .transition(.opacity)
                .zIndex(3)
            }
            // essais automatiques : aperçu de la réponse de Siri
            if ProcessInfo.processInfo.arguments.contains("-siri") {
                let r = ReponseSiri.maintenant()
                ZStack {
                    Color.black.opacity(0.75).ignoresSafeArea()
                    VStack(alignment: .leading, spacing: 12) {
                        Text("« Dis Siri, où est le père Noël dans SantaTrackExplor ? »")
                            .font(.system(size: 15, weight: .semibold)).foregroundColor(.white.opacity(0.7))
                        Text(r.phrase).font(.system(size: 20, weight: .semibold)).foregroundColor(.white)
                        VueSiri(r: r).clipShape(RoundedRectangle(cornerRadius: 18))
                    }
                    .padding(20)
                }
                .zIndex(4)
            }
        }
        .animation(.easeInOut(duration: 0.3), value: app.suivi)
        .onChange(of: app.suivi) { s in
            if s { Sons.partage.quitterVillage() } else { Sons.partage.entrerVillage() }
        }
        .sheet(isPresented: $app.admin) { AdminView().environmentObject(app) }
        .onAppear { app.demarrerDirect() }
    }
}

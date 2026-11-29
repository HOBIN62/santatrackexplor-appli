import Foundation
import ActivityKit

/// Données de l'activité en direct (écran verrouillé) partagées entre l'appli et le widget.
struct ActiviteSuiviAttributs: ActivityAttributes {
    public struct ContentState: Codable, Hashable {
        /// "avant", "vol", "escale" ou "fini"
        var phase: String
        var ville: String
        var region: String
        /// Arrivée (en vol), départ (en escale) ou décollage (avant)
        var echeance: Date
        var cadeaux: Int64
        var debutTournee: Date
        var finTournee: Date
    }
}

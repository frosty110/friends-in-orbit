// swift-tools-version:5.9
//
// OrbitCore: the iPhone app's domain layer, as a Swift package so it builds and
// tests with `swift test` alone, without the app target or a simulator. The
// app (ios/Orbit, generated from ios/project.yml) depends on it.
import PackageDescription

let package = Package(
    name: "OrbitCore",
    platforms: [.iOS(.v17), .macOS(.v14)],
    products: [
        .library(name: "OrbitCore", targets: ["OrbitCore"]),
    ],
    targets: [
        .target(name: "OrbitCore", path: "Sources/OrbitCore"),
        .testTarget(
            name: "OrbitCoreTests",
            dependencies: ["OrbitCore"],
            path: "Tests/OrbitCoreTests"
        ),
    ]
)

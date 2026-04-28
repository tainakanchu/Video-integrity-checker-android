{
  description = "Video Integrity Checker (Android) dev shell";

  inputs = {
    nixpkgs.url = "github:NixOS/nixpkgs/nixos-24.05";
    flake-utils.url = "github:numtide/flake-utils";
  };

  outputs = { self, nixpkgs, flake-utils }:
    flake-utils.lib.eachDefaultSystem (system:
      let
        pkgs = import nixpkgs {
          inherit system;
          config = {
            allowUnfree = true;
            android_sdk.accept_license = true;
          };
        };

        androidComposition = pkgs.androidenv.composeAndroidPackages {
          buildToolsVersions = [ "34.0.0" ];
          platformVersions = [ "34" ];
          abiVersions = [ "arm64-v8a" ];
          includeEmulator = false;
          includeSystemImages = false;
          includeSources = false;
        };
      in
      {
        devShells.default = pkgs.mkShell {
          name = "vic-android";
          buildInputs = [
            pkgs.temurin-bin-17
            pkgs.kotlin
            pkgs.gradle
            androidComposition.androidsdk
          ];
          shellHook = ''
            export JAVA_HOME=${pkgs.temurin-bin-17}/lib/openjdk
            export ANDROID_HOME=${androidComposition.androidsdk}/libexec/android-sdk
            export ANDROID_SDK_ROOT="$ANDROID_HOME"
            export GRADLE_OPTS="-Dorg.gradle.project.android.aapt2FromMavenOverride=$ANDROID_HOME/build-tools/34.0.0/aapt2"
          '';
        };
      });
}

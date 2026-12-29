package com.dwyanelin.run.core.designsystem.theme

public object LightMapStyle {
    public const val JSON: String = """
        [
          {"elementType":"geometry","stylers":[{"color":"#f1f4f8"}]},
          {"elementType":"labels.icon","stylers":[{"visibility":"off"}]},
          {"elementType":"labels.text.fill","stylers":[{"color":"#64748b"}]},
          {"elementType":"labels.text.stroke","stylers":[{"color":"#f6f8fa"}]},
          {"featureType":"administrative","elementType":"geometry","stylers":[{"color":"#cbd5e1"}]},
          {"featureType":"poi","elementType":"geometry","stylers":[{"color":"#e8edf3"}]},
          {"featureType":"poi.park","elementType":"geometry","stylers":[{"color":"#e2efe7"}]},
          {"featureType":"road","elementType":"geometry.fill","stylers":[{"color":"#ffffff"}]},
          {"featureType":"road","elementType":"geometry.stroke","stylers":[{"color":"#dde3ec"}]},
          {"featureType":"road.arterial","elementType":"geometry","stylers":[{"color":"#f8fafc"}]},
          {"featureType":"road.highway","elementType":"geometry","stylers":[{"color":"#e2e8f0"}]},
          {"featureType":"transit","elementType":"geometry","stylers":[{"color":"#e6ecf2"}]},
          {"featureType":"water","elementType":"geometry","stylers":[{"color":"#d8e6f3"}]}
        ]
    """
}

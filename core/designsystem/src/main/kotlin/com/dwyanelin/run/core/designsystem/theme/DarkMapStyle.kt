package com.dwyanelin.run.core.designsystem.theme

public object DarkMapStyle {
    public const val JSON: String = """
        [
          {"elementType":"geometry","stylers":[{"color":"#0e1116"}]},
          {"elementType":"labels.icon","stylers":[{"visibility":"off"}]},
          {"elementType":"labels.text.fill","stylers":[{"color":"#6e7a8a"}]},
          {"elementType":"labels.text.stroke","stylers":[{"color":"#0e1116"}]},
          {"featureType":"administrative","elementType":"geometry","stylers":[{"color":"#252f3e"}]},
          {"featureType":"poi","elementType":"geometry","stylers":[{"color":"#131920"}]},
          {"featureType":"poi.park","elementType":"geometry","stylers":[{"color":"#111a16"}]},
          {"featureType":"road","elementType":"geometry.fill","stylers":[{"color":"#1c232e"}]},
          {"featureType":"road","elementType":"geometry.stroke","stylers":[{"color":"#141a22"}]},
          {"featureType":"road.arterial","elementType":"geometry","stylers":[{"color":"#222b38"}]},
          {"featureType":"road.highway","elementType":"geometry","stylers":[{"color":"#2a3546"}]},
          {"featureType":"transit","elementType":"geometry","stylers":[{"color":"#181f29"}]},
          {"featureType":"water","elementType":"geometry","stylers":[{"color":"#080b0f"}]}
        ]
    """
}

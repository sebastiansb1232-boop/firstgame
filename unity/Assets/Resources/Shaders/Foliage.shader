Shader "Maestro/Foliage" {
    Properties {
        _MainTex ("Textura (RGBA)", 2D) = "white" {}
        _Tint ("Tinte", Color) = (1, 1, 1, 1)
        _Cutoff ("Recorte", Range(0, 1)) = 0.45
        _Sway ("Balanceo", Range(0, 0.2)) = 0.05
    }
    SubShader {
        Tags { "Queue"="AlphaTest" "IgnoreProjector"="True" "RenderType"="TransparentCutout" }
        Cull Off
        CGPROGRAM
        #pragma surface surf Lambert vertex:vert addshadow
        sampler2D _MainTex;
        fixed4 _Tint;
        half _Cutoff;
        half _Sway;
        struct Input { float2 uv_MainTex; };
        void vert (inout appdata_full v) {
            float k = saturate(v.vertex.y / 8.0);
            v.vertex.x += sin(_Time.y * 1.7 + v.vertex.x * 2.0 + v.vertex.z) * _Sway * k;
            v.vertex.z += cos(_Time.y * 1.3 + v.vertex.z * 2.0) * _Sway * k;
        }
        void surf (Input IN, inout SurfaceOutput o) {
            fixed4 c = tex2D(_MainTex, IN.uv_MainTex);
            clip(c.a - _Cutoff);
            o.Albedo = c.rgb * _Tint.rgb;
            o.Alpha = 1;
        }
        ENDCG
    }
    FallBack "Transparent/Cutout/VertexLit"
}

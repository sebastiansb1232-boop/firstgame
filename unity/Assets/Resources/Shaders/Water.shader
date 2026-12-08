Shader "Maestro/Water" {
    Properties {
        _Normal ("Normales de olas", 2D) = "white" {}
        _Shallow ("Color somero", Color) = (0.12, 0.36, 0.30, 1)
        _Deep ("Color profundo", Color) = (0.01, 0.07, 0.11, 1)
    }
    SubShader {
        Tags { "Queue"="Transparent" "RenderType"="Transparent" }
        CGPROGRAM
        #pragma surface surf StandardSpecular alpha:fade nolightmap
        #pragma target 3.0
        sampler2D _Normal;
        fixed4 _Shallow;
        fixed4 _Deep;
        struct Input { float3 worldPos; };
        void surf (Input IN, inout SurfaceOutputStandardSpecular o) {
            float2 p = IN.worldPos.xz;
            float t = _Time.y;
            float3 n1 = tex2D(_Normal, p * 0.083 + float2(t * 0.021, t * 0.013)).xyz * 2 - 1;
            float3 n2 = tex2D(_Normal, p * 0.31 + float2(-t * 0.037, t * 0.029)).xyz * 2 - 1;
            float3 n3 = tex2D(_Normal, p * 1.13 + float2(t * 0.05, -t * 0.04)).xyz * 2 - 1;
            float3 n = normalize(float3(n1.xy * 0.55 + n2.xy * 0.4 + n3.xy * 0.25, 1));
            o.Normal = n;
            o.Albedo = lerp(_Shallow.rgb, _Deep.rgb, 0.55);
            o.Specular = 0.05;
            o.Smoothness = 0.93;
            o.Alpha = 0.82;
        }
        ENDCG
    }
    FallBack "Transparent/Diffuse"
}
